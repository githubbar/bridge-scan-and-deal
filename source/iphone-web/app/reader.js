// Finds and names card corners in a camera picture. The networks and the pixel work run in cardnet.wasm.
export const RANKS = 'A23456789TJQK', SUITS = 'CDHS'; // order of the classifier's outputs
const DW = 96, DH = 72, N = DW * DH, STRIDE = 4, MIN_LOGIT = Math.log(.3 / .7);

export class CardReader {
  static async create(wasm, detector, classifier, maxCorners = 6) {
    const { instance } = await WebAssembly.instantiate(wasm, {});
    const r = new CardReader(); r.x = instance.exports; r.maxCorners = maxCorners;
    const u8 = new Uint8Array(r.x.memory.buffer);
    for (const [i, d] of [detector, classifier].entries()) {
      u8.set(new Uint8Array(d), r.x.web_file());
      if (r.x.web_load(i, d.byteLength) !== (i ? 10 : 19)) throw new Error('the card reader files are damaged');
    }
    r.frame = u8.subarray(r.x.web_frame(), r.x.web_frame() + 1600 * 1200 * 4);
    r.out = new Float32Array(r.x.memory.buffer, r.x.web_out(), 6 * N);
    return r;
  }

  /** Puts an RGBA picture (at most 1600 x 1200) in place for the reads that follow. */
  load(rgba, w, h) { this.frame.set(rgba); this.w = w; this.h = h; }

  /** Every readable corner in one section of the picture: {code: "QD", q, x, y, h} in picture pixels. */
  section(x0, y0, w, h) {
    if (this.x.web_detect(x0, y0, w, h, this.w) !== 0) throw new Error('the card reader is not loaded');
    const res = [];
    for (const c of this.corners(Math.min(384 / w, 288 / h))) {
      this.x.web_classify(x0, y0, w, h, this.w, c.x, c.y, c.ux, c.uy, c.h);
      const [rank, pr] = best(this.out, 0, 14), [suit, ps] = best(this.out, 14, 4);
      if (rank !== 13) res.push({ code: RANKS[rank] + SUITS[suit], q: pr * ps, x: x0 + c.x, y: y0 + c.y, h: c.h });
    }
    return res;
  }

  /** Peaks of the corner finder: heat, dx, dy, ln(h/16), upX, upY. */
  corners(scale) {
    const o = this.out, found = [];
    for (let y = 0; y < DH; y++) for (let x = 0; x < DW; x++) {
      const i = y * DW + x, v = o[i];
      if (v < MIN_LOGIT || !peak(o, x, y, v)) continue;
      const ux = o[4 * N + i], uy = o[5 * N + i], len = Math.hypot(ux, uy);
      if (len < .3) continue; // no clear direction: not an index
      found.push({ x: (x + .5 + o[N + i]) * STRIDE / scale, y: (y + .5 + o[2 * N + i]) * STRIDE / scale, ux: ux / len, uy: uy / len,
        h: 16 * Math.exp(Math.min(4, Math.max(-2, o[3 * N + i]))) / scale, score: v });
    }
    found.sort((a, b) => b.score - a.score);
    const keep = [];
    for (const c of found) {
      if (keep.length === this.maxCorners) break;
      if (keep.every(k => Math.hypot(k.x - c.x, k.y - c.y) >= .4 * Math.max(k.h, c.h))) keep.push(c);
    }
    return keep;
  }

  /** One confidence per card; two corners that agree count for more. */
  cards() {
    const m = {};
    for (const r of this.section(0, 0, this.w, this.h)) m[r.code] = r.code in m ? 1 - (1 - m[r.code]) * (1 - r.q) : r.q;
    return m;
  }

  /** A fanned hand: also looks at overlapping sections at twice the zoom. Best look at each card, x and y from 0 to 1. */
  fan() {
    const { w, h } = this, sw = w >> 1, sh = h >> 1, all = this.section(0, 0, w, h);
    for (let iy = 0; iy < 3; iy++) for (let ix = 0; ix < 3; ix++) all.push(...this.section(ix * (w - sw) >> 1, iy * (h - sh) >> 1, sw, sh));
    all.sort((a, b) => b.q - a.q);
    const kept = [], seen = {};
    for (const a of all) { // one printed corner is one card: the most confident reading wins
      if (kept.some(k => Math.hypot(k.x - a.x, k.y - a.y) < .3 * Math.max(k.h, a.h))) continue;
      kept.push(a); if (!(a.code in seen)) seen[a.code] = { q: a.q, x: a.x / w, y: a.y / h };
    }
    return seen;
  }
}

function best(o, at, n) {
  let m = -Infinity, k = 0, sum = 0;
  for (let i = 0; i < n; i++) if (o[at + i] > m) { m = o[at + i]; k = i; }
  for (let i = 0; i < n; i++) sum += Math.exp(o[at + i] - m);
  return [k, 1 / sum];
}

function peak(o, x, y, v) {
  for (let yy = Math.max(0, y - 1); yy <= Math.min(DH - 1, y + 1); yy++) for (let xx = Math.max(0, x - 1); xx <= Math.min(DW - 1, x + 1); xx++)
    if (o[yy * DW + xx] > v) return false;
  return true;
}
