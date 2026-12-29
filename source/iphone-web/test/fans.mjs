// Scores whole fanned hands, several looks at each, the way the app does.
import fs from 'node:fs'; import { CardReader } from '../app/reader.js'; import { HandCollector, fromModel } from '../app/logic.js';
const A = new URL('../app/', import.meta.url), rd = f => { const b = fs.readFileSync(new URL(f, A)); return b.buffer.slice(b.byteOffset, b.byteOffset + b.length); };
const r = await CardReader.create(rd('cardnet.wasm'), rd('models/fan_detector.bin'), rd('models/fan_classifier.bin'), 40);
const D = '/tmp/fan_unseen_held/', G = Object.groupBy(fs.readdirSync(D).sort(), f => f.slice(0, 2)); let ok = 0, bad = 0, open = 0, hit = 0, all = 0, wrong = 0, ms = 0, n = 0, looks = 0;
for (const fs_ of Object.values(G)) {
  const truth = fs_[0].replace('.rgba', '').split('_').pop().split('-').map(fromModel), c = new HandCollector([]); let hand = null;
  fs_.forEach((f, i) => { r.load(fs.readFileSync(D + f), 1600, 1200); const t = performance.now(), s = r.fan(); ms += performance.now() - t; n++;
    const m = Object.fromEntries(Object.entries(s).map(([k, v]) => [fromModel(k), v.q])), sure = Object.keys(m).filter(k => m[k] >= .8); hit += sure.filter(k => truth.includes(k)).length; wrong += sure.filter(k => !truth.includes(k)).length; all += 13;
    if (!hand && (hand = c.submit(i * 250, m))) looks += i + 1; });
  if (!hand) { open++; console.log('unfinished', c.found.length, truth.filter(x => !c.found.includes(x))); } else truth.every(x => hand.includes(x)) ? ok++ : bad++;
}
console.log({ hands: ok + bad + open, right: ok, wrongHands: bad, unfinished: open, cardsRead: `${hit}/${all}`, wrong, looksNeeded: +(looks / (ok + bad)).toFixed(1), msPerPicture: Math.round(ms / n) });
