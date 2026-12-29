// Cards, seats, boards, board files and the decisions made while reading. No screen or camera code here, so it can be tested alone.

export const RANK_ORDER = 'AKQJT98765432';
export const SUIT = { S: { symbol: '♠', word: 'spades', red: false }, H: { symbol: '♥', word: 'hearts', red: true },
  D: { symbol: '♦', word: 'diamonds', red: true }, C: { symbol: '♣', word: 'clubs', red: false } };
export const SUIT_ORDER = ['S', 'H', 'D', 'C'];
const RANK_WORDS = { A: 'ace', K: 'king', Q: 'queen', J: 'jack', T: 'ten', 9: 'nine', 8: 'eight', 7: 'seven', 6: 'six', 5: 'five', 4: 'four', 3: 'three', 2: 'two' };

/** A card is a two-letter code, suit then rank: "HT" is the ten of hearts. */
export const DECK = SUIT_ORDER.flatMap(s => [...RANK_ORDER].map(r => s + r));
const IN_DECK = new Set(DECK);
export const label = c => (c[1] === 'T' ? '10' : c[1]) + SUIT[c[0]].symbol;
export const spoken = c => `${RANK_WORDS[c[1]]} of ${SUIT[c[0]].word}`;
/** The card reader writes rank then suit ("QD"). */
export const fromModel = code => IN_DECK.has(code[1] + code[0]) ? code[1] + code[0] : null;

export const SEATS = ['N', 'E', 'S', 'W'];
export const WORD = { N: 'North', E: 'East', S: 'South', W: 'West' };
export const turn = (seat, k) => SEATS[(((SEATS.indexOf(seat) + k) % 4) + 4) % 4];
/** The seat that gets card number [i] (from 0): the dealer's left gets the first one. */
export const receiverOf = (dealer, i) => turn(dealer, 1 + i);
/** Where a seat is for the person sitting at the bottom edge of the phone. */
export const DIRECTIONS = ['you', 'left', 'across', 'right'];
export const directionOf = (seat, sitting) => DIRECTIONS[(SEATS.indexOf(seat) - SEATS.indexOf(sitting) + 4) % 4];
export const DIRECTION_WORDS = { you: 'to yourself', left: 'to your left', across: 'across the table', right: 'to your right' };

const pointsOf = cards => cards.reduce((n, c) => n + Math.max(0, 4 - RANK_ORDER.indexOf(c[1])), 0);
const bySuit = cards => Object.fromEntries(SUIT_ORDER.map(s => [s, [...RANK_ORDER].filter(r => cards.includes(s + r)).join('')]));

// ---- boards

const VULNERABLE = { None: 'None vulnerable', NS: 'North-South vulnerable', EW: 'East-West vulnerable', All: 'Both sides vulnerable' };

/** One complete board. [plan] maps each card to its seat; [dealt] means it has been dealt out with real cards. */
export class Board {
  constructor(number, dealer, vulnerable, plan, dealt = false) { Object.assign(this, { number, dealer, vulnerable, plan, dealt }); }
  cards(seat) { return DECK.filter(c => this.plan[c] === seat); }
  hand(seat) { return bySuit(this.cards(seat)); }
  points(seat) { return pointsOf(this.cards(seat)); }
  sameDeal(o) { return DECK.every(c => this.plan[c] === o.plan[c]); }
  copy(change) { return Object.assign(new Board(this.number, this.dealer, this.vulnerable, this.plan, this.dealt), change); }
  get title() { return `Board ${this.number}`; }
  get dealerWords() { return `${WORD[this.dealer]} deals`; }
  get vulnerableWords() { return VULNERABLE[this.vulnerable] ?? 'Vulnerability not given'; }
}

/** Standard dealer and vulnerability for a board number, as printed on duplicate boards. */
export const dealerOf = n => SEATS[(((n - 1) % 4) + 4) % 4];
export const vulnerableOf = n => { const i = (((n - 1) % 16) + 16) % 16; return ['None', 'NS', 'EW', 'All'][(i + (i >> 2)) % 4]; };

// ---- board files: PBN (Portable Bridge Notation) and LIN (Bridge Base Online), recognised from the content

export function parseBoards(raw) {
  const text = raw.replace(/^\uFEFF/, ''), problems = [];
  const format = /\[\s*Deal\s+"/i.test(text) ? 'PBN' : /(^|[|\s])md\|/i.test(text) ? 'LIN' : 'unknown';
  const all = format === 'PBN' ? pbn(text, problems) : format === 'LIN' ? lin(text, problems) : [];
  const boards = []; // result files repeat a board once per table
  for (const b of all) if (!boards.some(o => o.number === b.number && o.sameDeal(b))) boards.push(b);
  return { format, boards, problems: [...new Set(problems)] };
}

/** Writes boards as PBN 2.1. The tags without a value are required by the standard and stay empty. */
export function writeBoards(event, date, boards) {
  return '% PBN 2.1\r\n% EXPORT\r\n' + boards.map(b => {
    const deal = 'N:' + SEATS.map(s => Object.values(b.hand(s)).join('.')).join(' ');
    return Object.entries({ Event: event.replace(/"/g, "'").replace(/[\r\n]+/g, ' '), Site: '', Date: date, Board: b.number.replace(/"/g, "'"), West: '', North: '', East: '', South: '',
      Dealer: b.dealer, Vulnerable: b.vulnerable, Deal: deal, Scoring: '', Declarer: '', Contract: '', Result: '' }).map(([k, v]) => `[${k} "${v}"]\r\n`).join('') + '\r\n';
  }).join('');
}

const seatFrom = s => { const c = (s ?? '').trim()[0]?.toUpperCase(); return SEATS.includes(c) ? c : null; };
const whole = s => /^[+-]?\d+$/.test(s ?? '') ? parseInt(s, 10) : null;

function pbn(text, problems) {
  const out = []; let tags = {}, before = {};
  const flush = () => { if (tags.deal !== undefined) add(out, problems, tags.board, seatFrom(tags.dealer), tags.vulnerable, () => pbnDeal(tags.deal)); before = tags; tags = {}; };
  for (const m of text.matchAll(/\[\s*(\w+)\s+"([^"]*)"\s*]/g)) {
    const name = m[1].toLowerCase(); if (Object.hasOwn(tags, name)) flush();
    const v = m[2].trim(); tags[name] = v.startsWith('#') ? before[name] ?? '' : v; // "#" repeats the previous board's value
  }
  flush(); return out;
}

/** "N:AKQ.xx.x.x ..." - first hand's seat, then hands clockwise, suits spades to clubs. "-" is an unknown hand. */
function pbnDeal(s) {
  const at = s.indexOf(':'), first = seatFrom(at < 0 ? s : s.slice(0, at)); if (!first) throw new Error('no first seat');
  const hands = s.slice(at + 1).trim().split(/\s+/); if (hands.length !== 4) throw new Error(`${hands.length} hands instead of 4`);
  return complete(hands.map((h, i) => {
    if (h === '-') return [turn(first, i), []];
    const suits = h.split('.'); if (suits.length !== 4) throw new Error('a hand without four suits');
    return [turn(first, i), suits.flatMap((r, k) => cardsOf(SUIT_ORDER[k], r))];
  }));
}

function lin(text, problems) {
  const out = [], t = text.split('|'); let number = null, next = null, md = null, vul = null;
  const flush = () => {
    if (md !== null) { const d = md; add(out, problems, number, 'SWNE'[parseInt(d[0], 10) - 1] ?? null, vul, () => linDeal(d)); }
    md = vul = number = null;
  };
  for (let i = 0; i + 1 < t.length; i += 2) {
    const v = t[i + 1].trim();
    switch (t[i].trim().toLowerCase()) {
      case 'qx': flush(); next = v.replace(/^[oc]+/i, '').split(',')[0]; break;
      case 'md': flush(); md = v; number = next; next = null; break;
      case 'sv': vul = { n: 'NS', e: 'EW', b: 'All', o: 'None', 0: 'None', '-': 'None' }[v.toLowerCase()] ?? null; break;
      case 'ah': { const m = /Board\s+(\d+)/i.exec(v); if (m) { if (md !== null) number = m[1]; else next = m[1]; } }
    }
  }
  flush(); return out;
}

/** "3SAKHQ..,S..,S.." - dealer digit, then South, West, North and often no East. */
function linDeal(s) {
  const hands = s.slice(1).split(',');
  return complete(['S', 'W', 'N', 'E'].map((seat, i) => {
    let suit = null; const cards = [];
    for (const ch of (hands[i] ?? '').toUpperCase().replaceAll('10', 'T').replace(/\s/g, '')) {
      if (SUIT[ch]) suit = ch; else if (!suit) throw new Error('a card before its suit'); else cards.push(...cardsOf(suit, ch));
    }
    return [seat, cards];
  }));
}

const cardsOf = (suit, ranks) => [...ranks.toUpperCase().replaceAll('10', 'T').replaceAll('-', '')].map(r => { if (!IN_DECK.has(suit + r)) throw new Error(`unknown card "${r}"`); return suit + r; });

/** Checks the deal and works out a single missing hand. */
function complete(hands) {
  const plan = {};
  for (const [s, cs] of hands) for (const c of cs) { if (plan[c]) throw new Error(`${label(c)} appears twice`); plan[c] = s; }
  const empty = hands.filter(h => !h[1].length);
  if (empty.length === 1) for (const c of DECK) plan[c] ??= empty[0][0];
  for (const s of SEATS) { const n = Object.values(plan).filter(x => x === s).length; if (n !== 13) throw new Error(`${WORD[s]} has ${n} cards`); }
  return plan;
}

function add(out, problems, number, dealer, vul, deal) {
  const name = number && number.trim() && number !== '?' ? number : `${out.length + 1}`;
  try {
    const n = whole(name), v = { none: 'None', love: 'None', '-': 'None', o: 'None', ns: 'NS', 'n-s': 'NS', ew: 'EW', 'e-w': 'EW', all: 'All', both: 'All', b: 'All' }[(vul ?? '').toLowerCase()];
    out.push(new Board(name, dealer ?? (n !== null ? dealerOf(n) : 'N'), v ?? (n !== null ? vulnerableOf(n) : '?'), deal()));
  } catch (e) { problems.push(`Board ${name}: ${e.message}`); }
}

// ---- a deal in progress

/**
 * Cards in the order they were read. Without a [plan] the seat follows from the order, starting at the dealer's left. A plan says
 * which seat holds each card: complete in advance for a board from a file or a random deal, and growing as hands are read.
 */
export class HandLog {
  constructor(dealer, cards = [], plan = null) { Object.assign(this, { dealer, cards, plan }); }
  seatOf(i) { return this.plan ? this.plan[this.cards[i]] : receiverOf(this.dealer, i); }
  get missing() { const have = new Set(this.cards); return DECK.filter(c => !have.has(c)); }
  get complete() { return this.cards.length === 52 && !this.missing.length && SEATS.every(s => this.count(s) === 13); }
  held(seat) { return this.cards.filter((_, i) => this.seatOf(i) === seat); }
  count(seat) { return this.held(seat).length; }
  hand(seat) { return bySuit(this.held(seat)); }
  /** The finished deal as a numbered board, with the standard dealer and vulnerability for that number. */
  toBoard(n) {
    if (!this.complete) throw new Error('only a complete deal can become a board');
    return new Board(`${n}`, dealerOf(n), vulnerableOf(n), Object.fromEntries(this.cards.map((c, i) => [c, this.seatOf(i)])));
  }
  toJSON() { return { dealer: this.dealer, cards: this.cards, plan: this.plan }; }
  static from(o) { return new HandLog(o.dealer, o.cards, o.plan); }
}

/** A fair random deal: 13 cards to each seat. */
export function randomPlan() {
  const d = [...DECK], r = new Uint32Array(1);
  for (let i = 51; i > 0; i--) { const lim = 2 ** 32 - 2 ** 32 % (i + 1); do crypto.getRandomValues(r); while (r[0] >= lim); const j = r[0] % (i + 1); [d[i], d[j]] = [d[j], d[i]]; }
  return Object.fromEntries(d.map((c, i) => [c, SEATS[i % 4]]));
}

// ---- deciding when a card has been read

const SURE = .8, CLEAR = .9, VERY_CLEAR = .95, WINDOW = 400, HOLD = 1000, AWAY = 1200, GONE = 1300;

/**
 * Turns the readings of single pictures into cards. Cards are reported in the order they first appeared: the next card often
 * peeks out of the pack before the current one is clear, and reporting it first would swap two seats.
 */
export class Decoder {
  constructor(allowRepeats) { this.allowRepeats = allowRepeats; this.maps = ['votes', 'hints', 'firstSeen', 'lastSeen', 'waiting', 'logged']; for (const m of this.maps) this[m] = new Map(); }

  /** [seen]: confidence per card in this picture. Call for every picture. Returns {kind: 'logged' | 'unsure' | 'repeat', code}. */
  submit(t, seen) {
    const out = [], sure = Object.entries(seen).filter(e => e[1] >= SURE);
    for (const [c, q] of sure) {
      const v = vote(this.votes, c, t, q);
      if (this.logged.has(c)) { const e = this.again(c, t, v); if (e) out.push(e); if (this.logged.has(c)) continue; }
      if (q >= CLEAR) { if (t - (this.lastSeen.get(c) ?? -Infinity) > HOLD) this.firstSeen.set(c, t); this.lastSeen.set(c, t); }
      // Three pictures, or two very clear ones when the phone runs slowly.
      const slow = v.length >= 2 && v.at(-1).t - v.at(-2).t >= 60 && v.every(x => x.q >= VERY_CLEAR);
      if ((v.length >= 3 || slow) && !this.waiting.has(c)) this.waiting.set(c, this.firstSeen.get(c) ?? t);
    }
    while (this.waiting.size) {
      const [c, since] = [...this.waiting].reduce((a, b) => b[1] < a[1] ? b : a);
      if ([...this.firstSeen].some(([d, f]) => d !== c && !this.logged.has(d) && !this.waiting.has(d) && f < since && t - this.lastSeen.get(d) < HOLD)) break;
      this.waiting.delete(c); this.logged.set(c, t); this.hints.delete(c); out.push({ kind: 'logged', code: c });
    }
    // Weaker hints: ask for the card again if it left without being read.
    for (const [c, q] of Object.entries(seen)) if (q >= .5 && !this.logged.has(c)) vote(this.hints, c, t, q);
    for (const [c, v] of this.hints) if (t - v.at(-1).t > GONE && !this.waiting.has(c)) {
      this.hints.delete(c); if (v.length >= 4 && !this.logged.has(c)) out.push({ kind: 'unsure', code: c }); break;
    }
    return out;
  }

  /** A card already read: silent while it lingers, one event when it comes back. */
  again(c, t, v) {
    if (t - this.logged.get(c) <= AWAY) { this.logged.set(c, t); return null; }
    if (v.length < 3) return null;
    this.logged.set(c, t);
    if (!this.allowRepeats) return { kind: 'repeat', code: c };
    this.forget(c); this.firstSeen.set(c, t); this.lastSeen.set(c, t); this.waiting.set(c, t);
    return null;
  }

  /** Undo: the card may be read again once it is next shown. */
  forget(c) { for (const m of this.maps) this[m].delete(c); }
}

function vote(map, c, t, q) {
  let v = map.get(c); if (!v) map.set(c, v = []);
  while (v.length && t - v[0].t > WINDOW) v.shift();
  v.push({ t, q }); return v;
}

/** Gathers one 13-card hand from many looks at a fan. Cards already in other hands are ignored. */
export class HandCollector {
  constructor(taken) { this.taken = new Set(taken); this.votes = new Map(); this.steadySince = -1; }
  /** Cards seen often enough to count, best first. */
  get found() { return [...this.votes].filter(e => e[1].n >= 3).sort((a, b) => b[1].weight - a[1].weight).map(e => e[0]); }
  get tooMany() { return this.found.length > 13; }
  /** [seen]: confidence per card in one picture. Returns the hand once it is certain. */
  submit(t, seen) {
    for (const [c, q] of Object.entries(seen)) if (q >= SURE && !this.taken.has(c)) { const v = this.votes.get(c) ?? { n: 0, weight: 0 }; v.n++; v.weight += q; this.votes.set(c, v); }
    const f = this.found, w = i => this.votes.get(f[i]).weight;
    // A card seen far less often than the rest may be a misread standing in for a hidden one.
    const clear = f.length < 13 ? false : f.length === 13 ? w(12) >= .34 * w(6) : w(12) >= 3 * w(13);
    if (!clear) { this.steadySince = -1; return null; }
    if (this.steadySince < 0) this.steadySince = t;
    return t - this.steadySince >= 500 ? f.slice(0, 13) : null;
  }
}

// ---- board sets

const pad = n => `${n}`.padStart(2, '0');
export const fileDate = (d = new Date()) => `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())}`;
export const wordDate = (d = new Date()) => `${d.getDate()} ${'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split(' ')[d.getMonth()]} ${d.getFullYear()}`;

/** A named list of boards: an opened file, or boards read from real cards. */
export class BoardSet {
  constructor(id, name, boards) { Object.assign(this, { id, name, boards }); }
  get dealtCount() { return this.boards.filter(b => b.dealt).length; }
  get summary() { const n = this.boards.length, d = this.dealtCount; return `${n} board${n === 1 ? '' : 's'}` + (d === 0 ? '' : d === n ? ', all dealt' : `, ${d} dealt`); }
  get nextNumber() { return Math.max(0, ...this.boards.map(b => whole(b.number) ?? 0)) + 1; }
  /** The first board not dealt yet, looking onwards from [after] and then from the start; null if there is none. */
  nextToDeal(after = -1) {
    const n = this.boards.length;
    for (let k = 1; k <= n; k++) { const i = (after + k) % n; if (!this.boards[i].dealt) return i; }
    return null;
  }
  get text() { return writeBoards(this.name, fileDate(), this.boards); }
  /** A name every file system accepts. */
  get fileName() { return (this.name.replace(/[^\p{L}\p{N} ._-]/gu, ' ').replace(/\s+/g, ' ').trim().slice(0, 60) || 'Boards') + '.pbn'; }
}

/** Keeps every board set in the phone's own storage for this app, each as the text of a PBN file. */
export class Library {
  constructor(store) { this.store = store; }
  list() {
    const ids = []; for (let i = 0; i < this.store.length; i++) { const k = this.store.key(i); if (k.startsWith('set:')) ids.push(k.slice(4)); }
    return ids.sort((a, b) => b - a).map(i => this.load(i)).filter(Boolean);
  }
  load(id) {
    try {
      const o = JSON.parse(this.store.getItem('set:' + id)); if (!o) return null;
      const boards = parseBoards(o.file).boards; for (const i of o.dealt) if (boards[i]) boards[i].dealt = true;
      return new BoardSet(id, o.name, boards);
    } catch { return null; }
  }
  save(s) {
    s.name = s.name.replace(/[\r\n]+/g, ' ');
    this.store.setItem('set:' + s.id, JSON.stringify({ name: s.name, file: s.text, dealt: s.boards.flatMap((b, i) => b.dealt ? [i] : []) }));
  }
  create(name, boards = []) {
    let id = Date.now(); while (this.store.getItem('set:' + id) !== null) id++;
    const s = new BoardSet(`${id}`, name, boards); this.save(s); return s;
  }
  delete(id) { this.store.removeItem('set:' + id); }
  /** Reads a PBN or LIN file into a new set. A file that is already here is opened again instead of being copied. */
  import(fileName, content) {
    const r = parseBoards(content); if (!r.boards.length) return { set: null, alreadyHere: false, ...r };
    const same = this.list().find(s => s.boards.length === r.boards.length && s.boards.every((b, i) => b.sameDeal(r.boards[i])));
    const name = fileName.replace(/\.(pbn|lin|txt)$/i, '').trim() || 'Opened file';
    return { ...r, set: same ?? this.create(name, r.boards), alreadyHere: !!same };
  }
  /** Adds a deal read from real cards to set [id], or to today's own set when [id] is empty. Returns [set, place]. */
  add(id, log) {
    const today = 'My boards, ' + wordDate(), s = (id && this.load(id)) || this.list().find(x => x.name === today) || this.create(today);
    s.boards.push(log.toBoard(s.nextNumber)); this.save(s); return [s, s.boards.length - 1];
  }
}
