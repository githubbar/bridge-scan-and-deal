// Runs the two card networks on the CPU. No libc, no NDK: compiles with plain clang for any Android ABI.
// Layout: HWC activations, weights in blocks of 8 output channels. Not re-entrant (static buffers): call from one thread.
#ifndef __wasm__
#include <jni.h>
#endif
typedef float v4 __attribute__((vector_size(16), aligned(4)));
typedef unsigned char u8;

#define EXPORT __attribute__((visibility("default")))
#ifndef MAXW
#define MAXW (4 << 20)
#endif
static float weights[MAXW] __attribute__((aligned(64)));     // both files, about 0.9 M floats plus padding
static float pad[(144 + 2) * (192 + 2) * 16 + 64] __attribute__((aligned(64)));
static float in0[288 * 384 * 3], tS[144 * 192 * 16], tA[72 * 96 * 24], tA2[72 * 96 * 24], tB[36 * 48 * 48], tB2[36 * 48 * 48],
    tC[18 * 24 * 64], tC2[18 * 24 * 64], tD[9 * 12 * 96], tD2[9 * 12 * 96], tL[72 * 96 * 40], tM[72 * 96 * 40], tN[72 * 96 * 40];
static float c1[64 * 48 * 16], c2[32 * 24 * 32], c3[32 * 24 * 32], c4[16 * 12 * 56], c5[16 * 12 * 56], c6[8 * 6 * 96], c7[8 * 6 * 96], c8[8 * 6 * 64], c9[96], c10[24];

// clang may turn loops into these calls, and there is no libc to supply them
__attribute__((no_builtin)) void *memcpy(void *d, const void *s, __SIZE_TYPE__ n) { u8 *a = d; const u8 *b = s; while (n--) *a++ = *b++; return d; }
__attribute__((no_builtin)) void *memset(void *d, int c, __SIZE_TYPE__ n) { u8 *a = d; while (n--) *a++ = (u8)c; return d; }

typedef struct { int ci, co, k, s, relu; const float *w, *b; } Layer;
static Layer det[24], cls[12];
static int nDet, nCls, used;

static inline v4 splat(float f) { return (v4){f, f, f, f}; }
static inline v4 relu(v4 a) { return (v4)((__typeof__(a > a))a & (a > splat(0))); }

/** 8 output channels at n (1..3) neighbouring pixels. */
static inline __attribute__((always_inline)) void block(const float *restrict in, int row, int step, const Layer *l, const float *restrict w, const float *b, float *restrict out, int n, int stride_out, int co) {
    v4 a[3][2];
    for (int i = 0; i < n; i++) { a[i][0] = *(const v4 *)b; a[i][1] = *(const v4 *)(b + 4); }
    const int m = l->k * l->ci;
    for (int y = 0; y < l->k; y++) {
        const float *p = in + y * row;
        for (int j = 0; j < m; j++, w += 8) {
            const v4 w0 = *(const v4 *)w, w1 = *(const v4 *)(w + 4);
            for (int i = 0; i < n; i++) { const v4 x = splat(p[j + i * step]); a[i][0] += x * w0; a[i][1] += x * w1; }
        }
    }
    for (int i = 0; i < n; i++) {
        if (l->relu) { a[i][0] = relu(a[i][0]); a[i][1] = relu(a[i][1]); }
        float *o = out + i * stride_out;
        if (co >= 8) { *(v4 *)o = a[i][0]; *(v4 *)(o + 4) = a[i][1]; }
        else for (int c = 0; c < co; c++) o[c] = a[i][c >> 2][c & 3];
    }
}

static void conv(const Layer *l, const float *in, int h, int w, float *out) {
    const int p = l->k / 2, ci = l->ci, co = l->co, s = l->s, ow = (w - 1) / s + 1, oh = (h - 1) / s + 1;
    int row = w * ci;
    if (p) {     // zero border, so the kernel never needs a bounds check
        row = (w + 2 * p) * ci;
        memset(pad, 0, sizeof(float) * p * row);
        memset(pad + (h + p) * row, 0, sizeof(float) * p * row);
        for (int y = 0; y < h; y++) {
            float *q = pad + (y + p) * row;
            for (int x = 0; x < p * ci; x++) q[x] = q[row - 1 - x] = 0;
            q += p * ci;
            const float *r = in + y * w * ci;
            for (int x = 0; x < w * ci; x++) q[x] = r[x];
        }
        in = pad;
    }
    const int wb = l->k * l->k * ci * 8;
    for (int y = 0; y < oh; y++)
        for (int c = 0; c < co; c += 8) {
            const float *wt = l->w + (c / 8) * wb, *b = l->b + c, *src = in + y * s * row;
            float *o = out + (y * ow) * co + c;
            int x = 0;
            for (; x + 3 <= ow; x += 3) block(src + x * s * ci, row, s * ci, l, wt, b, o + x * co, 3, co, co - c);
            for (; x < ow; x++) block(src + x * s * ci, row, s * ci, l, wt, b, o + x * co, 1, co, co - c);
        }
}

/** out += 2x nearest-neighbour upsampled small */
static void addUp(float *out, const float *small, int h, int w, int c) {
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        float *o = out + (y * w + x) * c; const float *s = small + ((y / 2) * (w / 2) + x / 2) * c;
        for (int i = 0; i < c; i++) o[i] += s[i];
    }
}

/** Reads the weight file: n, then per layer {ci, co, k, s, relu}, weights, biases. Returns the number of layers, or -1. */
EXPORT int cardnet_load(int which, const u8 *d, int len) {
    if (which == 0) used = 0;
    Layer *l = which ? cls : det;
    const float *f = (const float *)d; const int *h = (const int *)d;
    int at = 0, n = h[at++], total = len / 4;
    if (n > (which ? 12 : 24)) return -1;
    for (int i = 0; i < n; i++, l++) {
        if (at + 5 > total) return -1;
        l->ci = h[at]; l->co = h[at + 1]; l->k = h[at + 2]; l->s = h[at + 3]; l->relu = h[at + 4]; at += 5;
        int c8 = (l->co + 7) / 8 * 8, nw = c8 * l->k * l->k * l->ci + c8;
        if (at + nw > total || used + nw > MAXW) return -1;
        for (int j = 0; j < nw; j++) weights[used + j] = f[at + j];
        l->w = weights + used; l->b = l->w + nw - c8; used += nw; at += nw;
    }
    if (which) nCls = n; else nDet = n;
    return n;
}

/** rgb: 288 x 384 x 3 bytes. out: 6 planes of 72 x 96. */
EXPORT int cardnet_detect(const u8 *rgb, float *out) {
    if (nDet != 19) return -1;
    const Layer *l = det;
    for (int i = 0; i < 288 * 384 * 3; i++) in0[i] = ((float)rgb[i] - 128.f) * (1 / 64.f);
    conv(l++, in0, 288, 384, tS);
    conv(l++, tS, 144, 192, tA2); conv(l++, tA2, 72, 96, tA);
    conv(l++, tA, 72, 96, tB); conv(l++, tB, 36, 48, tB2); conv(l++, tB2, 36, 48, tB);
    conv(l++, tB, 36, 48, tC); conv(l++, tC, 18, 24, tC2); conv(l++, tC2, 18, 24, tC);
    conv(l++, tC, 18, 24, tD2); conv(l++, tD2, 9, 12, tD);
    conv(l++, tD, 9, 12, tL); addUp(tC, tL, 18, 24, 64); conv(l++, tC, 18, 24, tC2);
    conv(l++, tC2, 18, 24, tL); addUp(tB, tL, 36, 48, 48); conv(l++, tB, 36, 48, tB2);
    conv(l++, tB2, 36, 48, tL); conv(l++, tA, 72, 96, tM); addUp(tM, tL, 72, 96, 32);
    conv(l++, tM, 72, 96, tN); conv(l++, tN, 72, 96, tL);
    for (int c = 0; c < 6; c++) for (int i = 0; i < 72 * 96; i++) out[c * 72 * 96 + i] = tL[i * 6 + c];
    return 0;
}

/** rgb: one 64 x 48 x 3 crop. out: 14 rank logits, 4 suit logits. */
EXPORT int cardnet_classify(const u8 *rgb, float *out) {
    if (nCls != 10) return -1;
    const int N = 64 * 48 * 3;
    int sum = 0; for (int i = 0; i < N; i++) sum += rgb[i];
    const float m = (float)sum / N; float v = 0;
    for (int i = 0; i < N; i++) { float d = (float)rgb[i] - m; in0[i] = d; v += d * d; }
    const float k = 1.f / __builtin_sqrtf(v / N + 25.f);
    for (int i = 0; i < N; i++) in0[i] *= k;
    const Layer *l = cls;
    conv(l++, in0, 64, 48, c1); conv(l++, c1, 64, 48, c2); conv(l++, c2, 32, 24, c3); conv(l++, c3, 32, 24, c4); conv(l++, c4, 16, 12, c5);
    conv(l++, c5, 16, 12, c6); conv(l++, c6, 8, 6, c7); conv(l++, c7, 8, 6, c8);
    conv(l++, c8, 1, 1, c9); conv(l++, c9, 1, 1, c10);
    for (int i = 0; i < 18; i++) out[i] = c10[i];
    return 0;
}

/** YUV_420_888 (full-range BT.601, what Android cameras deliver) to RGBA. */
EXPORT void cardnet_yuv(const u8 *y, int ys, const u8 *u, const u8 *v, int uvs, int uvp, int w, int h, u8 *out) {
    for (int j = 0; j < h; j++) {
        const u8 *yp = y + j * ys, *up = u + (j / 2) * uvs, *vp = v + (j / 2) * uvs;
        for (int i = 0; i < w; i++, out += 4) {
            int Y = yp[i] << 10, U = up[(i >> 1) * uvp] - 128, V = vp[(i >> 1) * uvp] - 128;
            int r = (Y + 1436 * V + 512) >> 10, g = (Y - 352 * U - 731 * V + 512) >> 10, b = (Y + 1815 * U + 512) >> 10;
            out[0] = r < 0 ? 0 : r > 255 ? 255 : r; out[1] = g < 0 ? 0 : g > 255 ? 255 : g; out[2] = b < 0 ? 0 : b > 255 ? 255 : b; out[3] = 255;
        }
    }
}

#ifndef __wasm__
// ---- JNI: org.bridgecards.recognizer.NativeCornerModels
#define J(name) EXPORT JNIEXPORT JNICALL Java_org_bridgecards_recognizer_NativeCornerModels_##name
#define PIN(a) (*e)->GetPrimitiveArrayCritical(e, a, 0)
#define UNPIN(a, p, mode) (*e)->ReleasePrimitiveArrayCritical(e, a, p, mode)

jint J(load)(JNIEnv *e, jclass c, jint which, jbyteArray a) {
    int n = (*e)->GetArrayLength(e, a); u8 *p = PIN(a); if (!p) return -1;
    int r = cardnet_load(which, p, n); UNPIN(a, p, JNI_ABORT); return r;
}
jint J(run)(JNIEnv *e, jclass c, jint which, jbyteArray a, jint offset, jfloatArray o, jint outOffset) {
    u8 *p = PIN(a); if (!p) return -1;
    float *q = PIN(o); if (!q) { UNPIN(a, p, JNI_ABORT); return -1; }
    int r = which ? cardnet_classify(p + offset, q + outOffset) : cardnet_detect(p + offset, q + outOffset);
    UNPIN(o, q, 0); UNPIN(a, p, JNI_ABORT); return r;
}
void J(yuv)(JNIEnv *e, jclass c, jobject y, jint ys, jobject u, jobject v, jint uvs, jint uvp, jint w, jint h, jbyteArray out) {
    const u8 *yp = (*e)->GetDirectBufferAddress(e, y), *up = (*e)->GetDirectBufferAddress(e, u), *vp = (*e)->GetDirectBufferAddress(e, v);
    if (!yp || !up || !vp) return;
    u8 *p = PIN(out); if (!p) return;
    cardnet_yuv(yp, ys, up, vp, uvs, uvp, w, h, p); UNPIN(out, p, 0);
}
#endif
