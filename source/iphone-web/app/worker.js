// Reads pictures away from the screen's thread. Messages in: {kind} once, then {rgba, w, h, t}. Out: {ready} or {error}, then results.
import { CardReader } from './reader.js';
let reader, kind;

const get = async f => { const r = await fetch(new URL(f, import.meta.url)); if (!r.ok) throw new Error(`${f} did not load`); return r.arrayBuffer(); };

self.onmessage = async ({ data: m }) => {
  try {
    if (m.kind) {
      kind = m.kind;
      const files = await Promise.all([get('cardnet.wasm'), get(`models/${kind}_detector.bin`), get(`models/${kind}_classifier.bin`)]);
      reader = await CardReader.create(...files, kind === 'fan' ? 40 : 6);
      postMessage({ ready: true });
      return;
    }
    const a = performance.now();
    reader.load(new Uint8ClampedArray(m.rgba), m.w, m.h);
    const seen = kind === 'fan' ? reader.fan() : reader.cards();
    postMessage({ seen, t: m.t, ms: performance.now() - a, rgba: m.rgba }, [m.rgba]);
  } catch (e) { postMessage({ error: String(e?.message ?? e), rgba: m.rgba }); }
};
