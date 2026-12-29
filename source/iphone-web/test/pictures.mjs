// Scores the web reader on the generated pictures of an unseen deck.
import fs from 'node:fs'; import { CardReader } from '../app/reader.js';
const A = new URL('../app/', import.meta.url), rd = f => { const b = fs.readFileSync(new URL(f, A)); return b.buffer.slice(b.byteOffset, b.byteOffset + b.length); };
const r = await CardReader.create(rd('cardnet.wasm'), rd('models/corner_detector.bin'), rd('models/corner_classifier.bin'));
let n = 0, right = 0, wrong = 0, conf = 0, cw = 0, ms = 0, det = 0; const L = JSON.parse(fs.readFileSync('/tmp/pf/list.json')), out = [];
for (const p of L) {
  r.load(fs.readFileSync(p.f), 1280, 960); let t = performance.now(); const got = r.section(0, 0, 1280, 960); ms += performance.now() - t; t = performance.now(); r.x.web_detect(0, 0, 1280, 960, 1280); det += performance.now() - t; out.push(got);
  for (const c of p.cor) if (c.vis > .93 && c.h > 24) { n++; const m = got.filter(g => Math.hypot(g.x - c.x, g.y - c.y) < .35 * c.h); if (!m.length) continue; const ok = m.some(g => g.code === c.code); ok ? right++ : wrong++; if (m.some(g => g.q >= .8)) ok ? conf++ : cw++; }
}
fs.writeFileSync('/tmp/pf/web.json', JSON.stringify(out));
console.log({ clearCorners: n, right, wrong, confident: conf, confidentWrong: cw, msPerPicture: +(ms / L.length).toFixed(1), msFinder: +(det / L.length).toFixed(1) });
