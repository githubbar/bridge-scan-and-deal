// The screens of Bridge Scan and Deal.
import { SEATS, WORD, SUIT, SUIT_ORDER, DECK, DIRECTION_WORDS, label, spoken, fromModel, turn, directionOf, dealerOf, vulnerableOf, HandLog, randomPlan, Decoder, HandCollector, Library } from './logic.js';
import { Camera, Reader } from './camera.js';
import { unlock, wake, beep, say, hush } from './sound.js';

const VERSION = '1.0', root = document.getElementById('screen');

// ---- small tools

/** Builds an element. Suit symbols get a mark that stops iPhones from drawing them as emoji. */
function h(tag, props = {}, ...kids) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) if (k in e && k !== 'list') e[k] = v; else e.setAttribute(k, v);
  put(e, ...kids); return e;
}
const plain = s => String(s).replace(/[♠♥♦♣✓]/g, '$&\uFE0E');
const put = (e, ...kids) => e.replaceChildren(...kids.flat().filter(k => k != null && k !== false).map(k => k instanceof Node ? k : plain(k)));
const svg = (cls, box, inner) => { const d = document.createElement('div'); d.innerHTML = `<svg class="${cls}" viewBox="${box}" aria-hidden="true">${inner}</svg>`; return d.firstChild; };
const button = (cls, words, onclick) => h('button', { className: 'b ' + cls, type: 'button', onclick }, words);
const main = (w, f) => button('main', w, f), second = (w, f) => button('second', w, f), quiet = (w, f) => button('quiet', w, f);
const row = (...k) => h('div', { className: 'row' }, ...k), stack = (...k) => h('div', { className: 'stack' }, ...k), grow = () => h('div', { className: 'grow' });
/** A button whose label shows a choice; each tap moves to the next one. */
const choice = (now, change) => { const b = second(now(), () => { change(); put(b, now()); }); return b; };
/** Works only when held: hands and cards brush the screen while dealing. */
function hold(words, act) {
  const b = second(words); b.classList.add('hold'); let timer = 0;
  const off = () => { clearTimeout(timer); timer = 0; b.classList.remove('down'); };
  b.onpointerdown = () => { off(); b.classList.add('down'); timer = setTimeout(() => { off(); act(); }, 500); };
  b.onpointerup = b.onpointercancel = b.onpointerleave = off; b.oncontextmenu = e => e.preventDefault();
  b.onclick = e => { if (e.detail === 0) act(); }; // keyboard and VoiceOver
  return b;
}
const bar = (title, more) => h('div', { className: 'bar' },
  h('button', { className: 'back', ariaLabel: 'Back', type: 'button', onclick: back }, svg('', '0 0 13 22', '<path d="M11 2 2 11l9 9" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>')),
  h('h1', {}, title), more && h('button', { className: 'more', type: 'button', onclick: more[1] }, more[0]));
const steps = (...s) => h('ol', { className: 'steps' }, s.map(x => h('li', {}, h('span', {}, x))));
const suitText = s => h('span', { className: SUIT[s].red ? 'red' : 'black' }, SUIT[s].symbol);
const plural = (n, w) => `${n} ${w}${n === 1 ? '' : 's'}`;

function sheet(fill) {
  return new Promise(done => {
    const d = h('dialog'); let answer = null;
    const close = v => { answer = v; d.close(); };
    d.onclose = () => { d.remove(); done(answer); }; d.onclick = e => { if (e.target === d) close(null); };
    put(d, ...fill(close)); document.body.append(d); d.showModal();
  });
}
const choose = (title, items) => sheet(close => [h('div', { className: 'in' }, h('h2', {}, title)), h('div', { className: 'list' }, items.map((x, i) => h('button', { type: 'button', onclick: () => close(i) }, x))), h('div', { className: 'end' }, second('Cancel', () => close(null)))]);
const tell = (title, words) => sheet(close => [h('div', { className: 'in' }, h('h2', {}, title), h('p', {}, words)), h('div', { className: 'end' }, main('OK', () => close(true)))]);
const confirmed = (title, words, yes) => sheet(close => [h('div', { className: 'in' }, h('h2', {}, title), h('p', {}, words)), h('div', { className: 'end stack' }, main(yes, () => close(true)), second('Cancel', () => close(null)))]);
const ask = (title, now, number) => sheet(close => {
  const f = h('input', { value: now, ariaLabel: title, type: 'text', inputMode: number ? 'numeric' : 'text', autocomplete: 'off', maxLength: number ? 4 : 80 });
  const ok = () => close(f.value.trim()); f.onkeydown = e => { if (e.key === 'Enter') ok(); }; setTimeout(() => { f.focus(); f.select(); }, 50);
  return [h('div', { className: 'in' }, h('h2', {}, title), f), h('div', { className: 'end row' }, second('Cancel', () => close(null)), main('Save', ok))];
});
function toast(words) { document.querySelector('.toast')?.remove(); const t = h('div', { className: 'toast', role: 'status' }, words); document.body.append(t); setTimeout(() => t.remove(), 3200); }

// ---- what the app remembers

const store = (() => { try { localStorage.setItem('t', '1'); localStorage.removeItem('t'); return localStorage; } catch { // private browsing: works, but nothing is kept
  const m = new Map(); return { get length() { return m.size; }, key: i => [...m.keys()][i], getItem: k => m.get(k) ?? null, setItem: (k, v) => { m.set(k, String(v)); }, removeItem: k => { m.delete(k); } }; } })();
const library = new Library(store);
const DEFAULTS = { voice: true, showCards: false, frontForFans: true, randomSeats: false, sitting: 'S', camera: '' };
const prefs = new Proxy({}, {
  get: (_, k) => { try { return JSON.parse(store.getItem('pref:' + k)) ?? DEFAULTS[k]; } catch { return DEFAULTS[k]; } },
  set: (_, k, v) => { try { store.setItem('pref:' + k, JSON.stringify(v)); } catch {} return true; },
});
const draft = { get: () => { try { const o = JSON.parse(store.getItem('draft')); return o && { log: HandLog.from(o.log), set: o.set }; } catch { return null; } }, set: (log, set) => store.setItem('draft', JSON.stringify({ log, set })), clear: () => store.removeItem('draft') };
/** Runs a change that writes to the phone, and says so if there is no room. */
function kept(f) { try { return f(); } catch (e) { tell('Could not save', 'The phone has no room left for this app. Delete some boards and try again.'); throw e; } }

const isPhoneApple = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const installed = navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;

// ---- moving between screens. Each screen may have leave() and guard(); guard() returning true keeps the screen when the user goes back.

let place = history.state?.i ?? 0, trail = [], screen = {}, returning = false;
try { trail = JSON.parse(sessionStorage.trail ?? '[]'); } catch {}
const here = () => location.hash.replace(/^#\/?/, '');
const keepTrail = () => { try { sessionStorage.trail = JSON.stringify(trail); } catch {} };
function go(to) { trail = trail.slice(0, place + 1); history.pushState({ i: ++place }, '', '#/' + to); trail[place] = to; keepTrail(); draw(); }
function swap(to) { if (here() === to) { draw(); return; } if (place > 0 && trail[place - 1] === to) { screen.guard = null; history.back(); return; } history.replaceState({ i: place }, '', '#/' + to); trail[place] = to; keepTrail(); draw(); }
function back() { if (screen.guard?.()) return; screen.guard = null; if (place > 0) history.back(); else swap(''); }
addEventListener('popstate', e => {
  if (returning) { returning = false; return; }
  const to = e.state?.i ?? 0, was = trail[place];
  if (screen.guard?.()) { returning = true; history.go(place - to); return; }
  if (to > 0 && to < place && here() === was) { place = to; screen.guard = null; history.back(); return; } // the same list twice in a row
  place = to; trail[place] = here(); keepTrail(); draw();
});

function draw() {
  screen.leave?.(); screen = {}; document.body.className = ''; tint('#ffffff'); root.className = ''; document.querySelectorAll('dialog').forEach(d => d.close()); document.querySelector('.toast')?.remove();
  const [name, a = '', b] = here().split('/');
  const f = { '': home, set: boards, deal: () => live('file', a, +b), record: () => live('record', a), practice: () => live('practice', ''), scan, hands, draft: byHand, settings }[name] ?? home;
  f(a, +b); scrollTo(0, 0);
}
const tint = c => { document.querySelector('meta[name=theme-color]').content = c; }; // the colour around the page
const show = (cls, ...kids) => { root.className = cls; put(root, ...kids); };

// ---- home

const FILE_LIMIT = 5e6;
function pickFile() {
  const f = h('input', { type: 'file' }); f.onchange = () => f.files[0] && openFile(f.files[0]); f.click(); screen.picker = f; // no file types: iPhones would grey out .pbn and .lin
}
async function openFile(f) {
  try {
    if (f.size > FILE_LIMIT) throw new Error('It is too large.');
    const r = library.import(f.name, new TextDecoder().decode(await f.arrayBuffer()));
    take(r);
  } catch (e) { tell('Could not open that file', e.name === 'QuotaExceededError' ? 'The phone has no room left for this app. Delete some boards and try again.' : e.message || 'Unknown problem.'); }
}
function take(r) {
  if (!r.set) { tell('No boards found', r.format === 'unknown' ? 'This app reads PBN and LIN files. PDF hand records do not work.' : `The file has no complete deal. ${r.problems.slice(0, 3).join('. ')}`); return; }
  go('set/' + r.set.id);
  if (r.problems.length) tell('Some boards were skipped', `${plural(r.problems.length, 'board')} could not be read: ${r.problems.slice(0, 3).join('; ')}`);
}

function home() {
  const all = library.list();
  show('home', h('h1', {}, 'Bridge Scan and Deal'), h('div', { className: 'suits', ariaHidden: 'true' }, SUIT_ORDER.map(suitText)),
    isPhoneApple && !installed && h('section', { className: 'panel tinted' }, h('h2', {}, 'Put it on your Home Screen first'),
      h('p', {}, 'Open Safari’s Share menu and choose Add to Home Screen. Then open the app from its icon. It keeps its own boards there and works without a connection.')),
    h('section', { className: 'panel' }, h('h2', {}, 'From a file to the table'), h('p', {}, 'Open a PBN or LIN file, then deal its boards with any shuffled pack.'), main('Open a board file', pickFile)),
    h('section', { className: 'panel' }, h('h2', {}, 'From the table to a file'), h('p', {}, 'Read real cards and keep them as boards, ready to save or share.'), row(main('Scan hands', () => go('scan')), main('Deal a pack', () => go('record')))),
    h('h2', {}, 'Your boards'),
    all.length ? all.map(s => h('button', { className: 'line', type: 'button', onclick: () => go('set/' + s.id) }, h('span', {}, h('b', {}, s.name), h('small', {}, s.summary)), h('i', { ariaHidden: 'true' }, '›')))
      : h('p', {}, 'Files you open and boards you read from cards will appear here.'),
    h('div', { style: 'margin-top:16px' }, row(quiet('Try reading cards', () => go('practice')), quiet('Settings', () => go('settings')))));
}

// ---- one set of boards. The list never shows the cards.

function boards(id) {
  const set = library.load(id); if (!set) { swap(''); return; }
  const keep = () => { kept(() => library.save(set)); boards(id); };
  const edit = async () => {
    switch (await choose(set.name, ['Rename', set.dealtCount ? 'Mark all as not dealt' : 'Mark all as dealt', 'Delete these boards'])) {
      case 0: { const n = await ask('Name', set.name); if (n) { set.name = n; keep(); } break; }
      case 1: { const to = !set.dealtCount; set.boards.forEach(b => { b.dealt = to; }); keep(); break; }
      case 2: if (await confirmed(`Delete "${set.name}"?`, 'The boards are removed from this app. Files you saved or shared stay where they are.', 'Delete')) { library.delete(id); back(); }
    }
  };
  const menu = async i => {
    const b = set.boards[i];
    switch (await choose(b.title, ['Deal this board', 'Show the hands', b.dealt ? 'Mark as not dealt' : 'Mark as dealt', 'Change its number', 'Delete it'])) {
      case 0: go(`deal/${id}/${i}`); break;
      case 1: go(`hands/${id}/${i}`); break;
      case 2: b.dealt = !b.dealt; keep(); break;
      case 3: { const s = await ask('Board number', b.number, true), n = +s; if (s === null) break;
        if (/^\d+$/.test(s) && n >= 1 && n <= 9999) { set.boards[i] = b.copy({ number: `${n}`, dealer: dealerOf(n), vulnerable: vulnerableOf(n) }); keep(); } else toast('Not changed.'); break; }
      case 4: if (await confirmed(`Delete ${b.title}?`, 'Its cards are removed from this set.', 'Delete')) { set.boards.splice(i, 1); keep(); }
    }
  };
  const next = set.nextToDeal(), file = boardFile(set);
  show('', bar(set.name, ['Edit', edit]), h('p', {}, set.summary),
    h('div', { className: 'stack', style: 'margin-top:14px' },
      next !== null ? main(`Deal Board ${set.boards[next].number}`, () => go(`deal/${id}/${next}`)) : set.boards.length > 0 && main('Deal them all again', () => { set.boards.forEach(b => { b.dealt = false; }); keep(); }),
      set.boards.length > 0 && (file.share ? isPhoneApple ? second('Share or save file', file.share) : row(second('Share file', file.share), second('Save file', file.save)) : second('Save file', file.save)),
      quiet('Add a board from real cards', async () => { const k = await choose('Add a board', ['Scan the four hands', 'Deal a shuffled pack']); if (k !== null) go(`${k ? 'record' : 'scan'}/${id}`); })),
    h('ul', { className: 'boards' }, set.boards.map((b, i) => h('li', {}, h('button', { type: 'button', onclick: () => menu(i) },
      h('span', { className: 'n' }, b.number), h('span', { className: 'w' }, b.dealerWords, h('small', {}, b.vulnerableWords)), b.dealt && h('span', { className: 'd' }, '✓ Dealt'))))));
}

/** Ways to hand the PBN file on. On an iPhone the share sheet also holds "Save to Files". */
function boardFile(set) {
  const make = type => new File([set.text], set.fileName, { type });
  const can = ['application/octet-stream', 'text/plain'].find(t => { try { return navigator.canShare?.({ files: [make(t)] }); } catch { return false; } });
  const save = () => {
    const url = URL.createObjectURL(make('application/octet-stream')), a = h('a', { href: url, download: set.fileName }); document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(url), 60000);
    toast(`Saved ${plural(set.boards.length, 'board')}.`);
  };
  return { save, share: can && (() => navigator.share({ files: [make(can)] }).catch(e => { if (e.name !== 'AbortError') save(); })) };
}

// ---- parts shared by the two camera screens

/** Keeps the screen on while [on] says so; the phone drops the lock whenever the app is hidden. */
function awake() {
  let lock = null, on = true;
  const get = async () => { try { if (on && document.visibilityState === 'visible') lock = await navigator.wakeLock?.request('screen'); if (!on) lock?.release(); } catch {} };
  get(); return { again: get, end: () => { on = false; lock?.release?.().catch(() => {}); } };
}

/** The camera with its reader. [onSeen] gets each result while [reading] is true. */
class Eyes {
  constructor(kind, onSeen, onStatus) {
    this.kind = kind; this.reading = false; this.problem = null; this.up = false; this.count = 0; this.onStatus = onStatus; this.closed = false; this.loaded = false; this.wake = awake();
    this.reader = new Reader(kind, kind === 'fan' ? 2 : 1, r => {
      if (this.closed) return; this.count++; if (this.count === 1) this.since = performance.now();
      if (this.reading && r.t >= this.from) onSeen(r, this.camera);
    }, e => { this.fail(`Card reading stopped: ${e}`); });
    this.reader.ready.then(() => { this.loaded = true; this.onStatus(); }, e => this.fail(`Card reading could not start: ${e.message}`));
    this.seen = () => { if (document.visibilityState !== 'visible') return; this.wake.again(); wake(); if (this.up && !this.camera.live) this.open(this.front); };
    document.addEventListener('visibilitychange', this.seen);
  }
  fail(p) { if (this.closed) return; this.problem = p; this.onStatus(); }
  async open(front) {
    this.up = false; this.front = front; this.camera?.close(); const c = this.camera = new Camera(); this.onStatus();
    c.onFrame = () => { if (this.reading && this.reader.idle) { const p = c.grab(); if (p) this.reader.submit(p); } };
    try {
      await (this.kind === 'fan' ? c.open(front, 1600, 1200, 30, 1600) : c.open(front, 1280, 960, 60, 1280));
      if (c === this.camera && !this.closed) { this.up = true; this.problem = null; this.onStatus(); }
    } catch (e) { if (c === this.camera) this.fail(e.message); }
  }
  get ready() { return this.up && this.loaded && !this.problem; }
  start() { this.from = performance.now(); this.count = 0; this.reading = true; }
  stop() {
    if (this.count > 20) prefs.camera = `${this.camera.report}. The app read ${Math.round((this.count - 1) / (performance.now() - this.since) * 10000) / 10} a second.`;
    this.reading = false;
  }
  close() { if (this.reading) this.stop(); this.closed = true; this.camera?.close(); this.reader.close(); this.wake.end(); document.removeEventListener('visibilitychange', this.seen); }
}

const outcome = (mark, amber, title, about, ...acts) => show('', h('div', { className: 'outcome' }, grow(), h('div', { className: 'mark' + (amber ? ' amber' : ''), ariaHidden: 'true' }, mark), h('h1', {}, title), h('p', {}, about), grow(), stack(...acts)));

/** The screen after a board was dealt or read. The hands stay hidden unless asked for. */
function finished(set, at, done, next) {
  const list = 'set/' + set.id; history.replaceState({ i: place }, '', '#/' + list); trail[place] = list; keepTrail(); // going back from here leads to the boards
  outcome('✓', false, `${set.boards[at].title} ${done}`, done === 'saved' ? `It is in "${set.name}".` : set.nextToDeal(at) === null ? 'That was the last one. All boards are dealt.' : '13 cards to each seat.',
    next, second('Show the hands', () => go(`hands/${set.id}/${at}`)), quiet(done === 'saved' ? 'Save or share the file' : 'Back to the boards', () => swap('set/' + set.id)));
}
const counts = log => SEATS.map(s => `${s} ${log.count(s)}`).join('     ');
const LAY = 'Turn the screen brightness up, then lay the phone flat on the table, camera end away from you.';
const PASS = 'Pass each card face down, about two card lengths above the camera, with one printed corner uncovered.';
const voiceChoice = () => choice(() => prefs.voice ? 'Voice: on' : 'Voice: off', () => { prefs.voice = !prefs.voice; });

// ---- cards passed over the front camera, one beep for each: a board from a set, a shuffled pack to keep, or practice

const ARROW = '<path d="M0-.48.42-.02H.17V.46H-.17V-.02H-.42z"/>';

function live(mode, id, index) {
  const set = mode === 'file' ? library.load(id) : null, board = set?.boards[index]; if (mode === 'file' && !board) { swap(''); return; }
  const deal = mode !== 'practice', mine = screen; let log, decoder, active = false, timers = [], paused = false;
  const later = (f, ms) => { const t = setTimeout(f, ms); timers.push(t); return t; }, quit = () => { timers.forEach(clearTimeout); timers = []; };
  const speak = s => { if (prefs.voice) say(s); };

  // before the start
  const start = main('Start', () => { unlock(); begin(); }), status = h('p', { className: 'status', role: 'status' });
  const eyes = new Eyes('corner', r => { for (const e of decoder.submit(r.t, r.seen)) event(e); }, () => {
    start.disabled = !eyes.ready; status.classList.toggle('bad', !!eyes.problem); put(status, eyes.problem ?? (eyes.ready ? '' : 'Starting the camera…'));
    if (active && eyes.problem) put(detail, eyes.problem);
  });
  const setup = () => show('', bar(mode === 'file' ? `Deal ${board.title}` : deal ? 'Deal a pack' : 'Try reading cards'),
    board && h('p', { className: 'lead' }, `${board.dealerWords}. ${board.vulnerableWords}.`), mode === 'record' && h('p', { className: 'lead' }, 'The app writes down who gets each card and keeps the deal as a new board.'),
    deal ? steps(LAY, 'Shuffle a full pack of 52 cards.', PASS, 'Wait for the beep, then deal the card where the arrow points.') : steps(LAY, PASS, 'One beep means the card was read. Its name appears here.'),
    grow(), deal && stack(row(choice(() => `You sit: ${WORD[prefs.sitting]}`, () => { prefs.sitting = turn(prefs.sitting, 1); }), voiceChoice()),
      mode === 'record' && choice(() => prefs.randomSeats ? 'Seats: chosen at random' : 'Seats: round the table', () => { prefs.randomSeats = !prefs.randomSeats; })), status, start);

  // while dealing
  const big = h('div', { className: 'big' }), detail = h('p', { className: 'detail', role: 'status' }), recent = h('p', { className: 'counts' }), far = h('div'), near = h('div');
  const name = (s, color = '') => { big.style.color = color; put(big, s); }, suitColor = c => SUIT[c[0]].red ? 'var(--red)' : '';
  /** Drawn anew on every call, so two cards in a row to the same seat still blink twice. */
  const point = (d, muted) => {
    far.className = 'arrows far ' + (d ?? ''); near.className = 'arrows near ' + (d ?? '');
    put(far, d && d !== 'you' && svg(muted ? 'muted' : '', '-.5 -.5 1 1', ARROW)); put(near, d === 'you' && svg(muted ? 'muted' : '', '-.5 -.5 1 1', ARROW));
  };
  const tally = () => put(recent, deal ? counts(log) : log.cards.slice(-13, -1).reverse().map(label).join('  '));
  const table = () => show('deal ' + (deal ? '' : 'practice'), deal ? far : grow(), big, detail, recent, deal ? near : grow(), deal ? row(hold('Hold to undo', undo), hold('Hold to stop', stop)) : hold('Hold to stop', stop));

  function begin() {
    log = board ? new HandLog(board.dealer, [], { ...board.plan }) : new HandLog(prefs.sitting, [], mode === 'record' && prefs.randomSeats ? randomPlan() : null);
    decoder = new Decoder(!deal); point(null); tally(); proceed();
  }
  function proceed() { paused = false; active = true; name(''); put(detail, ''); table(); later(() => { eyes.start(); ready(); }, 300); }
  function ready() { beep.ready(); name(deal && !log.cards.length ? 'Deal' : 'Ready', 'var(--soft)'); put(detail, `Pass ${log.cards.length ? 'the next' : 'the first'} card over the camera`); }

  function event(e) {
    if (!active) return;
    const c = fromModel(e.code), open = !deal || prefs.showCards; // may a card's name appear on screen?
    if (e.kind === 'unsure') { beep.unsure(); point(null); name(open ? `${label(c)}?` : 'Again', 'var(--amber)'); put(detail, 'Not sure. Show that card again.'); return; }
    if (e.kind === 'repeat') { // with names hidden, a card lying in view must not disturb the current arrow
      if (open) { const i = log.cards.indexOf(c); name(label(c), suitColor(c)); put(detail, `Already read as card ${i + 1}`); if (deal && i >= 0) point(directionOf(log.seatOf(i), prefs.sitting), true); } return;
    }
    beep.read(); log.cards.push(c);
    if (deal) {
      const seat = log.seatOf(log.cards.length - 1), d = directionOf(seat, prefs.sitting); point(d);
      if (prefs.showCards) name(`${label(c)}  ${WORD[seat]}`, suitColor(c)); else name(WORD[seat]);
      put(detail, `Card ${log.cards.length} of 52, ${DIRECTION_WORDS[d]}`); speak(prefs.showCards ? `${spoken(c)}, ${WORD[seat]}` : WORD[seat]);
    } else { name(label(c), suitColor(c)); put(detail, spoken(c)); speak(spoken(c)); }
    tally(); if (deal && log.complete) { eyes.stop(); last = later(complete, 1800); } // time to deal the last card
  }
  let last = 0;
  function undo() {
    if (!log.cards.length) return;
    const whole = log.complete, c = log.cards.pop(); decoder.forget(c[1] + c[0]); if (whole) { clearTimeout(last); eyes.start(); }
    point(null); name('Undone', 'var(--soft)'); put(detail, `Show that card again as card ${log.cards.length + 1}.`); tally();
  }
  function halt() { active = false; if (eyes.reading) eyes.stop(); quit(); }
  function stop() {
    if (!deal || !log.cards.length) { halt(); back(); return; }
    halt(); if (log.complete) { complete(); return; }
    paused = true; const n = log.cards.length;
    outcome(`${n}`, true, 'Paused', `${n} of 52 cards dealt. ${mode === 'file' ? `${board.title} is not finished.` : 'Nothing is saved until every card has a seat.'}`, main('Keep dealing', proceed),
      mode === 'record' && second('Enter the rest by hand', () => { kept(() => draft.set(log, id)); swap('draft/' + id); }), quiet('Stop without finishing', () => { paused = false; back(); }));
  }
  function complete() {
    if (!log.complete) return; halt(); let s, at, next = null;
    if (mode === 'file') { s = library.load(id); if (!s) { swap(''); return; } at = index; s.boards[at].dealt = true; kept(() => library.save(s)); const n = s.nextToDeal(at); if (n !== null) next = main(`Deal Board ${s.boards[n].number}`, () => swap(`deal/${id}/${n}`)); }
    else { [s, at] = kept(() => library.add(id, log)); next = main('Deal another pack', () => swap(`record/${s.id}`)); }
    finished(s, at, mode === 'file' ? 'dealt' : 'saved', next); eyes.close();
  }

  mine.leave = () => { halt(); hush(); eyes.close(); }; mine.guard = () => { if (!active) return false; const some = deal && log.cards.length > 0; if (some) stop(); return some; };
  Object.assign(mine, { event: e => event(e), eyes }); setup(); eyes.open(true);
}

// ---- four fanned hands, one after another. No card names appear while reading.

function scan(id) {
  let seat = 'N', log, collector = null, active = false, since = 0, hinted = false; const mine = screen, speak = s => { if (prefs.voice) say(s, false); };
  const start = main('Start', () => { unlock(); log = new HandLog('N', [], {}); proceed(); }), status = h('p', { className: 'status', role: 'status' });
  const eyes = new Eyes('fan', (r, cam) => {
    if (!active || !collector) return;
    const seen = {}, dots = []; for (const [k, v] of Object.entries(r.seen)) { const c = fromModel(k); seen[c] = v.q; if (v.q >= .8) dots.push(cam.place(v.x, v.y)); }
    look(r.t, seen, dots);
  }, () => { start.disabled = !eyes.ready; status.classList.toggle('bad', !!eyes.problem); put(status, eyes.problem ?? (eyes.ready ? '' : 'Starting the camera…')); if (active && eyes.problem) put(tip, eyes.problem); });

  const title = h('div', { className: 'title', role: 'status' }), found = h('div', { className: 'found' }), tip = h('p', { className: 'tip' }), totals = h('p', { className: 'counts' }), view = h('div', { className: 'view' });
  const fill = main('Fill in the last hand', () => { collector = null; accept(log.missing); });
  const dots = d => put(view, svg('', '0 0 300 400', '<rect x="1.5" y="1.5" width="297" height="397" rx="10" fill="none" stroke="#d9e1dd" stroke-width="1.5"/>' + d.map(([x, y]) => `<circle cx="${(x * 300).toFixed(1)}" cy="${(y * 400).toFixed(1)}" r="6.6" fill="#0e6042"/>`).join('')));

  function proceed() {
    active = true; eyes.start();
    show('deal', title, found, view, tip, totals, fill, row(hold('Hold to restart', next), hold('Hold to accept', () => accept(collector?.found.slice(0, 13) ?? []))), hold('Hold to stop', stop)); next();
  }
  function next() {
    collector = new HandCollector(log.cards); since = performance.now(); hinted = false;
    put(title, `Show ${WORD[seat]}`); put(found, '0 of 13'); put(tip, 'Hold the fan steady, then move it slightly.'); put(totals, counts(log));
    fill.hidden = !(SEATS.filter(s => log.count(s) === 13).length === 3 && log.missing.length === 13); dots([]); speak(`Show ${WORD[seat]}`);
  }
  function look(t, seen, places) {
    const hand = collector.submit(t, seen), n = collector.found.length; dots(places); put(found, `${Math.min(n, 13)} of 13`);
    if (collector.tooMany) put(tip, 'More than 13 cards are in view. Show one hand at a time.');
    else if (n > 0 && n < 13 && performance.now() - since > 8000) { put(tip, `${13 - n} still hidden. Spread the cards wider, or tilt the fan.`); if (!hinted) { hinted = true; speak(`${n} cards. Spread the fan wider.`); } }
    if (hand) accept(hand);
  }
  function accept(hand) {
    if (!active || !hand.length) return;
    for (const c of hand) { log.plan[c] = seat; log.cards.push(c); }
    beep.read(); speak(hand.length === 13 ? `${WORD[seat]} done.` : `${WORD[seat]}, ${hand.length} cards.`);
    const n = [1, 2, 3].map(k => turn(seat, k)).find(s => !log.count(s)); if (n) { seat = n; next(); } else if (log.complete) complete(); else finishByHand();
  }
  function halt() { active = false; collector = null; if (eyes.reading) eyes.stop(); }
  function finishByHand() { halt(); kept(() => draft.set(log, id)); swap('draft/' + id); }
  function stop() {
    halt(); if (!log.cards.length) { back(); return; }
    outcome(`${log.cards.length}`, true, 'Paused', `${log.cards.length} of 52 cards read. Nothing is saved until every card has a seat.`, main('Keep reading', proceed), second('Enter the rest by hand', finishByHand), quiet('Stop without saving', back));
  }
  function complete() {
    halt(); const [s, at] = kept(() => library.add(id, log));
    finished(s, at, 'saved', main('Read another board', () => swap(`scan/${s.id}`))); eyes.close();
  }

  mine.leave = () => { halt(); eyes.close(); }; mine.guard = () => { if (!active) return false; const some = log.cards.length > 0; if (some) stop(); return some; }; mine.eyes = eyes; mine.look = look;
  show('', bar('Scan hands'), h('p', { className: 'lead' }, 'The app reads the four hands one by one and keeps them as a new board.'),
    steps('Fan out all 13 cards of a hand so that every corner shows.', 'Hold the fan in front of the camera so it fills most of the view.', 'Move it slightly until you hear the beep. The app then asks for the next hand.'), grow(),
    stack(row(choice(() => prefs.frontForFans ? 'Camera: front' : 'Camera: back', () => { prefs.frontForFans = !prefs.frontForFans; eyes.open(prefs.frontForFans); }), voiceChoice()), choice(() => `First hand: ${WORD[seat]}`, () => { seat = turn(seat, 1); })), status, start);
  eyes.open(prefs.frontForFans);
}

// ---- four hands on green cloth

let weave = null;
function cloth() {
  if (!weave) { // a fine weave whose threads differ slightly
    const c = h('canvas', { width: 128, height: 128 }), g = c.getContext('2d'), p = g.createImageData(128, 128); let x = 7; const r = n => (x = (x * 1103515245 + 12345) % 2147483648) % n;
    const warp = Array.from({ length: 128 }, () => r(9) - 4), weft = Array.from({ length: 128 }, () => r(9) - 4);
    for (let j = 0; j < 128; j++) for (let i = 0; i < 128; i++) { const v = ((i >> 1) + (j >> 1) & 1 ? -5 + weft[j] : 5 + warp[i]) + r(9) - 4, k = (j * 128 + i) * 4; p.data[k] = 17 + v; p.data[k + 1] = 99 + v; p.data[k + 2] = 66 + v; p.data[k + 3] = 255; }
    g.putImageData(p, 0, 0); weave = c.toDataURL();
    document.head.append(h('style', {}, `body.cloth::before{background-image:radial-gradient(circle at 50% 42%,#aae6be2e 0,#0000 45%,#00140a78 100%),url(${weave});background-size:auto,64px}`));
  }
  document.body.className = 'cloth'; tint('#0e6042');
}

function compass(dealer, vulnerable) {
  const hot = s => vulnerable === 'All' || vulnerable === ('NS'.includes(s) ? 'NS' : 'EW');
  const side = (s, x, y, w, t) => `<rect x="${x}" y="${y}" width="${w}" height="${t}" rx="5" fill="${hot(s) ? '#c41e2a' : '#fff'}"/><text x="${x + w / 2}" y="${y + t / 2 + 6}" fill="${hot(s) ? '#fff' : '#181e1b'}">${s}</text>`;
  const at = { N: [50, 37], S: [50, 63], W: [37, 50], E: [63, 50] }[dealer];
  return svg('compass', '0 0 100 100', `<g font-family="-apple-system,Roboto,sans-serif" font-weight="700" font-size="17" text-anchor="middle">${side('N', 24, 0, 52, 22)}${side('S', 24, 78, 52, 22)}${side('W', 0, 24, 22, 52)}${side('E', 78, 24, 22, 52)}${at ? `<circle cx="${at[0]}" cy="${at[1]}" r="10" fill="#f0c446"/><text x="${at[0]}" y="${at[1] + 4.5}" font-size="13" fill="#181e1b">D</text>` : ''}</g>`);
}
/** The usual bridge diagram: North on top, West and East at the sides, South below. */
function diagram(dealer, vulnerable, hand, note) {
  const panel = s => h('section', { className: 'hand ' + s, ariaLabel: WORD[s] }, h('header', {}, WORD[s], h('small', {}, note(s))), Object.entries(hand(s)).map(([k, r]) =>
    h('div', {}, suitText(k), h('span', { className: r.length > 9 ? 'longer' : r.length > 6 ? 'long' : '' }, r ? [...r].map(x => x === 'T' ? '10' : x).join(' ') : '–'))));
  return h('div', { className: 'table' }, panel('N'), panel('W'), compass(dealer, vulnerable), panel('E'), panel('S'));
}

function hands(id, index) {
  const set = library.load(id), b = set?.boards[index]; if (!b) { swap(''); return; }
  const card = async (title, not) => {
    const seats = SEATS.filter(s => s !== not), i = await choose(`${title}: whose card?`, seats.map(s => WORD[s])); if (i === null) return null;
    const cards = b.cards(seats[i]), k = await choose(`${title}, from ${WORD[seats[i]]}`, cards.map(label)); return k === null ? null : cards[k];
  };
  /** Corrects a misread or misdealt board: both cards change hands, so every seat keeps 13. */
  const swapCards = async () => {
    const x = await card('First card'); if (!x) return; const y = await card(`Swap ${label(x)} with`, b.plan[x]); if (!y) return;
    set.boards[index] = b.copy({ plan: { ...b.plan, [x]: b.plan[y], [y]: b.plan[x] } }); kept(() => library.save(set)); hands(id, index);
  };
  cloth(); show('', bar(b.title), h('p', { className: 'note' }, `${b.dealerWords}. ${b.vulnerableWords}.`), grow(), diagram(b.dealer, b.vulnerable, s => b.hand(s), s => `${b.points(s)} HCP`), grow(),
    row(second('Swap two cards', swapCards), second('Deal it', () => go(`deal/${id}/${index}`))));
}

/** An unfinished reading whose last cards are entered by hand, and which then becomes a board. */
function byHand(id) {
  const d = draft.get(); if (!d) { swap(''); return; } const { log } = d, miss = log.missing, changed = () => { kept(() => draft.set(log, id)); byHand(id); };
  const words = log.complete ? 'Check the hands, then save them.' : !miss.length ? 'Every seat needs 13 cards. Remove a card and add it to the right seat.'
    : miss.length <= 8 ? `Missing: ${miss.map(label).join('  ')}.` + (log.plan ? '' : ' If one was skipped, later cards are in the wrong seat until you add it in its place.') : `${miss.length} cards have no seat yet.`;
  const add = second('Add a card', async () => {
    const k = await choose('Which card?', miss.map(label)); if (k === null) return; const c = miss[k];
    if (log.plan) { const s = await choose(`Who has ${label(c)}?`, SEATS.map(x => `${WORD[x]}, ${plural(log.count(x), 'card')}`)); if (s === null) return; log.plan[c] = SEATS[s]; log.cards.push(c); }
    else { const i = await choose(`Where was ${label(c)} dealt?`, ['First', ...log.cards.map((x, j) => `After ${j + 1}. ${label(x)}`)]); if (i === null) return; log.cards.splice(i, 0, c); }
    changed();
  });
  const remove = second('Remove a card', async () => { const i = await choose('Remove which card?', log.cards.map((c, j) => `${label(c)}, ${WORD[log.seatOf(j)]}`)); if (i === null) return; if (log.plan) delete log.plan[log.cards[i]]; log.cards.splice(i, 1); changed(); });
  cloth(); show('', bar(log.complete ? 'All 52 cards' : `${log.cards.length} of 52 cards`), h('p', { className: 'note' }, words), grow(), diagram(null, 'None', s => log.hand(s), s => plural(log.count(s), 'card')), grow(),
    stack(log.complete && second('Save as a board', () => { const [s, at] = kept(() => library.add(id, log)); draft.clear(); swap('set/' + s.id); setTimeout(() => toast(`Saved as ${s.boards[at].title}.`), 150); }), miss.length ? log.cards.length ? row(add, remove) : add : remove));
}

// ---- settings

function settings() {
  const option = (name, about, now, change) => h('div', { className: 'option' }, h('div', {}, h('b', {}, name), h('p', {}, about)), choice(now, change));
  show('', bar('Settings'), option('You sit', 'Your seat at the bottom edge of the phone.', () => WORD[prefs.sitting], () => { prefs.sitting = turn(prefs.sitting, 1); }),
    option('Voice', 'Says the seat for each card.', () => prefs.voice ? 'On' : 'Off', () => { prefs.voice = !prefs.voice; }),
    option('Card names while dealing', 'Keep this off, or the dealer will learn the hands.', () => prefs.showCards ? 'Shown' : 'Hidden', () => { prefs.showCards = !prefs.showCards; }),
    h('h2', {}, 'Privacy'), h('p', {}, 'Cards are read on this phone. Pictures are never sent or kept. Boards stay on this phone until you share them. Deleting the app also deletes its boards, so share a copy of the ones you need.'),
    h('h2', {}, 'About'), h('p', {}, `Bridge Scan and Deal ${VERSION} for iPhone. Needs iOS 16.4 or later.`),
    h('h2', {}, 'Camera'), h('p', { className: 'plain' }, `${prefs.camera || 'Read some cards first; the camera’s details then appear here.'}\n${navigator.userAgent}`));
}

// ---- start

const SIMD = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 96, 0, 1, 123, 3, 2, 1, 0, 10, 10, 1, 8, 0, 65, 0, 253, 15, 253, 98, 11]);
history.scrollRestoration = 'manual'; if (!history.state) { place = 0; history.replaceState({ i: 0 }, '', location.href); trail = [here()]; } else trail[place] = here(); keepTrail(); draw();
if (typeof WebAssembly !== 'object' || !WebAssembly.validate(SIMD)) tell('This phone needs an update', 'Reading cards needs iOS 16.4 or later. Update it in Settings, General, Software Update.');
if ('serviceWorker' in navigator && window.isSecureContext) navigator.serviceWorker.register('sw.js').catch(() => {});
navigator.storage?.persist?.().catch(() => {});
export { screen, library, prefs, go, draw }; // for tests
