// Browser build of the card reader: the same networks as cardnet.c plus the pixel work of FrameOps (Frame.kt), so that a
// camera frame only has to be copied into memory once.
#define MAXW 940000
#include "cardnet.c"
#define FW 1600

static u8 frame[FW * 1200 * 4], detIn[288 * 384 * 3], crop[64 * 48 * 3], file[2100000] __attribute__((aligned(16)));
static float out[6 * 72 * 96];

EXPORT u8 *web_frame(void) { return frame; }
EXPORT u8 *web_file(void) { return file; }
EXPORT u8 *web_det_in(void) { return detIn; }
EXPORT u8 *web_crop_in(void) { return crop; }
EXPORT float *web_out(void) { return out; }
EXPORT int web_load(int which, int len) { return cardnet_load(which, file, len); }

static inline int clampi(int v, int a, int b) { return v < a ? a : v > b ? b : v; }
static inline float clampf(float v, float a, float b) { return v < a ? a : v > b ? b : v; }

/** Area-averaged copy of the section (x0, y0, w, h) of a frame with [stride] pixels per line, then the corner finder. */
EXPORT int web_detect(int x0, int y0, int w, int h, int stride) {
    float sx = 384.f / w, sy = 288.f / h, s = sx < sy ? sx : sy;
    int ow = (int)(w * s + .5f), oh = (int)(h * s + .5f); if (ow > 384) ow = 384; if (oh > 288) oh = 288;
    if (ow < 384 || oh < 288) memset(detIn, 128, sizeof detIn);
    static int xa[384], xb[384];
    for (int x = 0; x < ow; x++) { xa[x] = clampi((int)__builtin_floorf(x / s + .01f), 0, w - 1); xb[x] = clampi((int)__builtin_ceilf((x + 1) / s - .01f), xa[x] + 1, w); }
    const u8 *src = frame + (y0 * stride + x0) * 4;
    for (int y = 0; y < oh; y++) {
        int ya = clampi((int)__builtin_floorf(y / s + .01f), 0, h - 1), yb = clampi((int)__builtin_ceilf((y + 1) / s - .01f), ya + 1, h);
        u8 *o = detIn + y * 384 * 3;
        for (int x = 0; x < ow; x++) {
            int r = 0, g = 0, b = 0, n = (yb - ya) * (xb[x] - xa[x]);
            for (int yy = ya; yy < yb; yy++) { const u8 *p = src + (yy * stride + xa[x]) * 4; for (int xx = xa[x]; xx < xb[x]; xx++, p += 4) { r += p[0]; g += p[1]; b += p[2]; } }
            *o++ = (r + n / 2) / n; *o++ = (g + n / 2) / n; *o++ = (b + n / 2) / n;
        }
    }
    return cardnet_detect(detIn, out);
}

/** Cuts out one corner, turned upright, and names it. (cx, cy) is in section pixels, (upx, upy) a unit vector. */
EXPORT int web_classify(int x0, int y0, int w, int h, int stride, float cx, float cy, float upx, float upy, float height) {
    const float step = height / (64 * .75f), ux = -upy * step, uy = upx * step, vx = -upx * step, vy = -upy * step;
    const u8 *src = frame + (y0 * stride + x0) * 4; u8 *o = crop; const int row = stride * 4;
    for (int j0 = 0; j0 < 64; j0++) for (int i0 = 0; i0 < 48; i0++) {
        float r = 0, g = 0, b = 0;
        for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) {
            float px = i0 + (i - 1) / 3.f - 24, py = j0 + (j - 1) / 3.f - 32;
            float x = clampf(cx + px * ux + py * vx, 0, w - 1.f), y = clampf(cy + px * uy + py * vy, 0, h - 1.f);
            int xi = (int)x, yi = (int)y; if (xi > w - 2) xi = w - 2; if (yi > h - 2) yi = h - 2;
            float fx = x - xi, fy = y - yi, a = (1 - fx) * (1 - fy), c = fx * (1 - fy), d = (1 - fx) * fy, e = fx * fy;
            const u8 *p = src + yi * row + xi * 4, *q = p + row;
            r += p[0] * a + p[4] * c + q[0] * d + q[4] * e; g += p[1] * a + p[5] * c + q[1] * d + q[5] * e; b += p[2] * a + p[6] * c + q[2] * d + q[6] * e;
        }
        *o++ = (int)(r / 9 + .5f); *o++ = (int)(g / 9 + .5f); *o++ = (int)(b / 9 + .5f);
    }
    return cardnet_classify(crop, out);
}
