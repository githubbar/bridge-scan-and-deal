// The whole app in Chrome at iPhone size, with simulated cards. usage: node test/e2e.mjs
import { createRequire } from 'node:module'; import fs from 'node:fs'; import a from 'node:assert/strict'; import { spawn } from 'node:child_process';
const { chromium } = createRequire('/opt/node22/lib/node_modules/')('playwright'); const D = new URL('.', import.meta.url).pathname, SH = '/tmp/shots/'; fs.mkdirSync(SH, { recursive: true });
const srv = spawn('node', [D + 'serve.mjs', '8123']); await new Promise(r => setTimeout(r, 500));
const b = await chromium.launch({ executablePath: '/usr/bin/google-chrome' }), c = await b.newContext({ viewport: { width: 393, height: 852 }, deviceScaleFactor: 2, hasTouch: true, isMobile: true, acceptDownloads: true, serviceWorkers: 'allow' });
await c.addInitScript({ path: D + 'fakecam.js' }); const p = await c.newPage(), errs = []; p.on('pageerror', e => errs.push(e.message)); p.on('console', m => m.type() === 'error' && errs.push(m.text()));
const shot = n => p.screenshot({ path: `${SH}${n}.png` }), tap = t => p.getByRole('button', { name: t, exact: true }).click(), txt = s => p.locator(s).first().innerText(); let done = 0; const ok = n => console.log('ok', ++done, n);
const holdDown = async t => { const q = await p.getByRole('button', { name: t }).boundingBox(); await p.mouse.move(q.x + 30, q.y + 20); await p.mouse.down(); await p.waitForTimeout(650); await p.mouse.up(); };
await p.goto('http://localhost:8123/'); await shot('01-home-empty');

// A file with 6 boards, one of them being the simulated pack in a known order.
const sim = JSON.parse(fs.readFileSync('/tmp/sim/deal.json')), L = await import('../app/logic.js');
const bs = Array.from({ length: 6 }, (_, i) => new L.HandLog('N', [...L.DECK], L.randomPlan()).toBoard(i + 1)); const file = L.writeBoards('Tuesday club', '2026.12.28', bs);
const open = async (name, content) => { const [ch] = await Promise.all([p.waitForEvent('filechooser'), tap('Open a board file')]); await ch.setFiles({ name, mimeType: 'application/octet-stream', buffer: Buffer.from(content) }); };
await open('Tuesday club.pbn', file); await p.getByRole('button', { name: 'Deal Board 1' }).waitFor(); await shot('02-boards'); ok('open a PBN file');
const [dl] = await Promise.all([p.waitForEvent('download'), tap('Save file')]); a.equal(dl.suggestedFilename(), 'Tuesday club.pbn'); const back = L.parseBoards(fs.readFileSync(await dl.path(), 'utf8')).boards; a.ok(back.length === 6 && back.every((x, i) => x.sameDeal(bs[i]))); ok('save gives the same boards');

// Deal Board 1 with the simulated pack.
await tap('Deal Board 1'); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); await shot('03-setup'); await tap('Start');
await p.waitForFunction(() => document.querySelector('.big')?.textContent === 'Deal'); await shot('04-ready');
await p.evaluate(n => { const s = window.__sim; s.n = n; s.get = i => `/sim/deal/${i}.jpg`; s.on = true; window.__seen = []; new MutationObserver(() => { const d = document.querySelector('.detail')?.textContent ?? ''; if (d.startsWith('Card ')) { const k = d.split(' ')[1]; if (window.__seen.at(-1)?.k !== k) window.__seen.push({ k, seat: document.querySelector('.big').textContent, arrow: document.querySelector('.arrows svg')?.parentElement.className }); } }).observe(document.getElementById('screen'), { childList: true, subtree: true, characterData: true }); }, sim.n);
const nth = async (k, n) => { await p.waitForFunction(k => window.__seen.length >= k, k, { timeout: 90000 }); await shot(n); }; await nth(3, '05-deal-a'); await nth(6, '05-deal-b'); await nth(9, '05-deal-c'); await nth(12, '05-deal-d');
await p.getByText('Board 1 dealt').waitFor({ timeout: 120000 }); await shot('06-dealt');
const seen = await p.evaluate(() => window.__seen), want = sim.order.map(k => L.WORD[bs[0].plan[k]]); a.equal(seen.length, 52); a.deepEqual(seen.map(x => x.seat), want);
const side = { N: 'across', E: 'right', S: 'you', W: 'left' }; seen.forEach((x, i) => a.ok(x.arrow.includes(side[bs[0].plan[sim.order[i]]]), `arrow ${i}`)); ok('all 52 cards sent to the right seat, with the right arrow');
await tap('Show the hands'); await p.locator('.table').waitFor(); await shot('07-hands'); a.ok((await p.locator('.hand.N').innerText()).includes(`${bs[0].points('N')} HCP`)); await p.getByRole('button', { name: 'Back' }).click(); ok('hands on green cloth');
await p.getByRole('button', { name: 'Deal Board 2' }).waitFor(); await shot('08-after-hands'); a.ok((await txt('main')).includes('✓')); await p.getByRole('button', { name: 'Back' }).click(); await p.getByText('Your boards').waitFor(); ok('back from the hands leads to the boards, then home');

// Record a shuffled pack.
await p.goto('http://localhost:8123/#/'); await p.reload(); await tap('Deal a pack'); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); await shot('09-record'); await tap('Start'); await p.waitForFunction(() => document.querySelector('.big')?.textContent === 'Deal');
await p.evaluate(n => { const s = window.__sim; s.n = n; s.get = i => `/sim/deal/${i}.jpg`; s.on = true; }, sim.n); await p.waitForFunction(() => document.querySelector('.detail')?.textContent.startsWith('Card 5 '), null, { timeout: 30000 });
await p.evaluate(() => { window.__sim.on = false; }); await holdDown('Hold to stop'); await p.getByText('Paused').waitFor(); await shot('10-paused'); await tap('Keep dealing'); await p.waitForFunction(() => document.querySelector('.big')?.textContent === 'Ready'); await p.evaluate(() => { window.__sim.on = true; });
await p.getByText('Board 1 saved').waitFor({ timeout: 120000 }); await tap('Save or share the file'); await p.getByRole('button', { name: 'Deal Board 1' }).waitFor(); ok('record with a pause');
const [d2] = await Promise.all([p.waitForEvent('download'), tap('Save file')]); const rec = L.parseBoards(fs.readFileSync(await d2.path(), 'utf8')).boards[0]; sim.order.forEach((k, i) => a.equal(rec.plan[k], L.receiverOf('S', i))); ok('the recorded file holds every card in the right hand');

// Four fans into the same set.
const fans = JSON.parse(fs.readFileSync('/tmp/sim/fan.json')); await tap('Add a board from real cards'); await shot('11-add'); await tap('Scan the four hands'); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); await shot('12-scan');
await p.evaluate(() => { const s = window.__sim; s.w = 1200; s.h = 1600; s.every = 220; }); await tap('Camera: front'); await tap('Camera: back'); await p.waitForFunction(() => !document.querySelector('.stack ~ .main')?.disabled, null, { timeout: 20000 }); await tap('Start');
await p.evaluate(() => { const s = window.__sim; s.hand = 0; s.n = 1e9; s.get = i => `/sim/fan/${s.hand}_${i % 12}.jpg`; s.on = true; });
for (let i = 0; i < 4; i++) { const seat = L.WORD[L.SEATS[i]]; await p.getByText(`Show ${seat}`).waitFor({ timeout: 60000 }); await p.evaluate(i => { window.__sim.hand = i; }, i); if (i === 1) { await p.waitForFunction(() => /^(9|1[0-3]) of/.test(document.querySelector('.found').textContent), null, { timeout: 60000 }); await shot('13-fan'); } }
await p.getByText('Board 2 saved').waitFor({ timeout: 90000 }); await shot('14-saved'); const got = await p.evaluate(async () => { const m = await import('/app.js'); const s = m.library.list().find(x => x.name.startsWith('My boards')); return s.boards[1].plan; });
fans.forEach((f, i) => f.forEach(k => a.equal(got[k], L.SEATS[i], k))); ok('four fans read into the right hands');

// By hand, practice, settings, offline.
await p.evaluate(() => { location.hash = '#/practice'; }); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); await p.evaluate(n => { const s = window.__sim; s.w = 960; s.h = 1280; s.every = 33; s.at = 0; }, 0); await p.reload(); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); await tap('Start'); await p.waitForFunction(() => document.querySelector('.big')?.textContent === 'Ready');
await p.evaluate(n => { const s = window.__sim; s.n = n; s.get = i => `/sim/deal/${i}.jpg`; s.on = true; }, sim.n); await p.waitForFunction(() => (document.querySelector('.counts')?.textContent ?? '').split('  ').length > 5, null, { timeout: 30000 }); await shot('15-practice'); const first = await txt('.counts'); a.deepEqual(first.replaceAll('\uFE0E', '').split(/\s+/).reverse().slice(0, 5), sim.order.slice(0, 5).map(L.label)); ok('practice names the cards'); await holdDown('Hold to stop');
await p.goto('http://localhost:8123/#/settings'); await p.reload(); await shot('16-settings'); console.log('   camera note:', (await txt('.plain')).split('\n')[0]);
await p.evaluate(() => { location.hash = '#/'; }); await p.waitForTimeout(300); await shot('17-home');
await p.evaluate(() => navigator.serviceWorker.ready); srv.kill(); await new Promise(r => setTimeout(r, 300)); await p.reload(); await p.getByText('Your boards').waitFor(); await p.evaluate(() => { location.hash = '#/practice'; }); await p.waitForFunction(() => !document.querySelector('.main').disabled, null, { timeout: 20000 }); ok('opens and reads cards with the server gone');
console.log(errs.length ? errs : 'no errors'); await b.close();
