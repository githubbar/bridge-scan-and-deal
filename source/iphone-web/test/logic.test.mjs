// The Android app's unit tests, for this version. Run with: node --test test/
import test from 'node:test'; import a from 'node:assert/strict';
import * as L from '../app/logic.js';
const held = (b, s) => Object.values(b.hand(s)).join('.');
const store = () => { const m = new Map(); return { get length() { return m.size; }, key: i => [...m.keys()][i], getItem: k => m.get(k) ?? null, setItem: (k, v) => m.set(k, v), removeItem: k => m.delete(k) }; };
const deals = {}; const deal = n => new L.HandLog('S', [...L.DECK], deals[n] ??= L.randomPlan());
const file = (...n) => L.writeBoards('Test', '2026.12.27', n.map((s, i) => deal(s).toBoard(i + 1)));

test('reads PBN', () => {
  const r = L.parseBoards(`% PBN 2.1\n[Event "Club game"]\n[Board "7"]\n[Dealer "S"]\n[Vulnerable "All"]\n[Deal "N:K62.T9.542.Q9874 J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2"]\n[Event "#"]\n[Board "8"]\n[Deal "E:J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2 -"]`);
  a.equal(r.format, 'PBN'); a.deepEqual(r.problems, []); a.deepEqual(r.boards.map(b => b.number), ['7', '8']); const b = r.boards[0];
  a.equal(b.dealer, 'S'); a.equal(b.vulnerable, 'All'); a.equal(held(b, 'N'), 'K62.T9.542.Q9874'); a.equal(held(b, 'W'), 'QT.KQ7642.KT7.J2');
  a.ok(b.sameDeal(r.boards[1])); a.equal(r.boards[1].dealer, 'W'); a.equal(r.boards[1].vulnerable, 'None');
});
test('reads LIN', () => {
  const r = L.parseBoards('qx|o7|md|1SA9874HA3DQ93CA63,SQTHKQ7642DKT7CJ2,SK62HT9D542CQ9874|rh||ah|Board 7|sv|b|pg||\nqx|c7|md|1SA9874HA3DQ93CA63,SQTHKQ7642DKT7CJ2,SK62HT9D542CQ9874|rh||ah|Board 7|sv|b|pg||');
  a.equal(r.format, 'LIN'); a.equal(r.boards.length, 1); const b = r.boards[0]; a.equal(b.number, '7'); a.equal(b.dealer, 'S'); a.equal(b.vulnerable, 'All');
  a.equal(held(b, 'E'), 'J53.J85.AJ86.KT5'); a.equal(held(b, 'N'), 'K62.T9.542.Q9874');
});
test('standard dealer and vulnerability', () => {
  const d = '[Deal "N:K62.T9.542.Q9874 J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2"]\n', r = L.parseBoards(Array.from({ length: 17 }, (_, i) => `[Board "${i + 1}"]\n${d}`).join('')).boards;
  a.equal(r.map(b => b.vulnerable).join(' '), 'None NS EW All NS EW All None EW All None NS All None NS EW None'); a.equal(r.map(b => b.dealer).join(''), 'NESWNESWNESWNESWN');
});
test('bad boards are reported, not dealt', () => {
  const r = L.parseBoards('[Board "1"]\n[Deal "N:K62.T9.542.Q9874 K53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2"]');
  a.equal(r.boards.length, 0); a.match(r.problems[0], /K♠ appears twice/); a.equal(L.parseBoards('hello').format, 'unknown');
});
test('writes PBN it can read', () => {
  const l = deal(1), b = L.parseBoards(L.writeBoards('Club "A"', '2026.12.27', [l.toBoard(12)])).boards[0];
  a.deepEqual({ ...b.plan }, Object.fromEntries(L.DECK.map(c => [c, l.plan[c]]).sort((x, y) => Object.keys(b.plan).indexOf(x[0]) - Object.keys(b.plan).indexOf(y[0])))); a.equal(b.number, '12'); a.equal(b.vulnerable, 'NS'); a.equal(b.dealer, 'W');
});
test('a fan needs thirteen steady cards', () => {
  const d = Object.keys(L.randomPlan()), hand = d.slice(0, 13), of = c => Object.fromEntries(c.map(x => [x, .9])), h = new L.HandCollector([]);
  for (let i = 0; i < 5; i++) a.equal(h.submit(i * 200, of(hand.slice(0, 12))), null);
  let got = null; for (let t = 1000; !got && t < 5000; t += 200) got = h.submit(t, of(t === 1200 ? [...hand, d[20]] : hand));
  a.deepEqual([...got].sort(), [...hand].sort()); const o = new L.HandCollector(hand); o.submit(0, of(hand)); a.deepEqual(o.found, []);
});
test('an opened file is kept with its marks', () => {
  const st = store(), lib = new L.Library(st), s = lib.import('Tuesday club.pbn', file(1, 2, 3)).set;
  a.equal(s.name, 'Tuesday club'); a.equal(s.summary, '3 boards'); a.equal(s.nextToDeal(), 0); s.boards[0].dealt = s.boards[2].dealt = true; lib.save(s);
  const n = new L.Library(st).load(s.id); a.deepEqual(n.boards.map(b => b.dealt), [true, false, true]); a.equal(n.summary, '3 boards, 2 dealt'); a.equal(n.nextToDeal(2), 1);
  a.ok(n.boards[1].sameDeal(deal(2).toBoard(1))); n.boards[1].dealt = true; a.equal(n.nextToDeal(), null); a.equal(n.summary, '3 boards, all dealt');
});
test('the same file is not copied', () => {
  const lib = new L.Library(store()), x = lib.import('a.pbn', file(1, 2)), y = lib.import('b.PBN', file(1, 2)), z = lib.import('c.pbn', file(1, 3));
  a.ok(!x.alreadyHere); a.ok(y.alreadyHere); a.equal(x.set.id, y.set.id); a.equal(lib.list().length, 2); a.ok(!z.alreadyHere);
});
test('a bad file adds nothing', () => { const lib = new L.Library(store()); a.equal(lib.import('x.pdf', '%PDF-1.4').set, null); a.equal(lib.list().length, 0); });
test('read cards become numbered boards', () => {
  const lib = new L.Library(store()), [s, i] = lib.add('', deal(5)); a.equal(i, 0); a.equal(s.boards[0].number, '1');
  const [t, j] = lib.add('', deal(6)); a.equal(s.id, t.id); a.equal(j, 1); a.equal(t.boards[1].number, '2'); a.equal(t.boards[1].dealer, 'E'); a.equal(t.boards[1].vulnerable, 'NS');
  const f = lib.import('Pairs.pbn', file(1, 2)).set, [u, k] = lib.add(f.id, deal(7)); a.equal(u.id, f.id); a.equal(u.boards[k].number, '3'); lib.delete(f.id); a.equal(lib.load(f.id), null); a.equal(lib.list().length, 1);
});
test('file names are safe', () => { a.equal(new L.BoardSet('1', 'Club 5/1: "A"', []).fileName, 'Club 5 1 A.pbn'); a.equal(new L.BoardSet('1', '//', []).fileName, 'Boards.pbn'); });
test('odd names survive', () => { const lib = new L.Library(store()), s = lib.create('Alex\'s "Friday"\nset', [deal(1).toBoard(1)]); a.equal(lib.load(s.id).name, 'Alex\'s "Friday" set'); a.equal(lib.load(s.id).boards.length, 1); });

const run = (d, from, n, code, q) => Array.from({ length: n }, (_, i) => d.submit(from + i * 33, code ? { [code]: q } : {})).flat();
const logged = code => ({ kind: 'logged', code });
test('beeps once per card and once per showing', () => {
  const d = new L.Decoder(false); a.deepEqual(run(d, 0, 60, 'QS', .95), [logged('QS')]); a.deepEqual(run(d, 2000, 60), []);
  a.deepEqual(run(d, 5000, 30, 'QS', .95), [{ kind: 'repeat', code: 'QS' }]); d.forget('QS'); a.deepEqual(run(d, 8000, 10, 'QS', .95), [logged('QS')]);
});
test('practice beeps again after the card leaves', () => { const d = new L.Decoder(true); a.equal(run(d, 0, 60, 'TH', .9).length, 1); run(d, 2000, 50); a.deepEqual(run(d, 4000, 60, 'TH', .9), [logged('TH')]); });
test('weak agreement is reported as unsure', () => { const d = new L.Decoder(false); a.deepEqual(run(d, 0, 5, '7H', .6), []); a.deepEqual(run(d, 200, 60), [{ kind: 'unsure', code: '7H' }]); a.deepEqual(run(d, 3000, 2, '7H', .99), []); });
test('a peeking card waits for the one ahead of it', () => {
  const d = new L.Decoder(false), got = [], f = (i, ...c) => got.push(...d.submit(i * 33, Object.fromEntries(c.map(x => [x, .96])))); f(0, 'AH'); f(1, 'AH', '5C'); for (let i = 2; i < 15; i++) f(i, '5C');
  a.deepEqual(got, []); for (let i = 15; i <= 20; i++) f(i, 'AH'); for (let i = 40; i <= 45; i++) f(i, '5C'); a.deepEqual(got, [logged('AH'), logged('5C')]);
});
test('a single misread only delays the real card', () => { const d = new L.Decoder(false), got = [...d.submit(0, { QD: .95 })]; for (let i = 1; i <= 60; i++) got.push(...d.submit(i * 33, { '6D': .96 })); a.deepEqual(got, [logged('6D')]); });
test('arrows follow the table', () => {
  a.deepEqual(['E', 'S', 'W', 'N'].map(s => L.directionOf(s, 'N')), ['left', 'across', 'right', 'you']); a.deepEqual(['N', 'E', 'S', 'W'].map(s => L.directionOf(s, 'S')), ['across', 'right', 'you', 'left']);
  for (const d of L.SEATS) a.equal(L.directionOf(L.receiverOf(d, 0), d), 'left');
});
test('hands, order and unfinished deals', () => {
  const l = new L.HandLog('W', [...L.DECK]); a.ok(l.complete); a.equal(l.hand('N').S, 'AT62'); const again = L.HandLog.from(JSON.parse(JSON.stringify(l))); a.deepEqual(again.cards, l.cards); a.equal(again.dealer, 'W');
  l.cards.splice(5, 1); a.ok(!l.complete); a.equal(L.fromModel('QD'), 'DQ'); a.equal(L.fromModel('X1'), null); a.equal(L.label('HT'), '10♥'); a.equal(L.spoken('HT'), 'ten of hearts');
});
test('random deals are fair in shape', () => { for (let i = 0; i < 200; i++) { const n = Object.values(L.randomPlan()); a.equal(n.length, 52); for (const s of L.SEATS) a.equal(n.filter(x => x === s).length, 13); } });
