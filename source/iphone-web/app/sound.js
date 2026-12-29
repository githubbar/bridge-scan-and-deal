// Beeps and the voice. iPhones only allow sound after a tap, so call unlock() from the Start button.
let ctx = null;

export function unlock() {
  // Without this an iPhone stays silent when its ring switch is off.
  try { if (navigator.audioSession) navigator.audioSession.type = 'playback'; } catch {}
  try {
    ctx ??= new (window.AudioContext ?? window.webkitAudioContext)({ latencyHint: 'interactive' });
    if (ctx.state !== 'running') ctx.resume().catch(() => {});
    const s = ctx.createBufferSource(); s.buffer = ctx.createBuffer(1, 1, 22050); s.connect(ctx.destination); s.start();
  } catch {}
}
/** After a call or another app took the sound away. */
export function wake() { if (ctx && ctx.state !== 'running') ctx.resume().catch(() => {}); }

function note(hz, at, length, volume = .5, type = 'sine') {
  if (!ctx) return; wake();
  const o = ctx.createOscillator(), g = ctx.createGain(), t = ctx.currentTime + at;
  o.type = type; o.frequency.value = hz; o.connect(g).connect(ctx.destination);
  g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(volume, t + .004); g.gain.setValueAtTime(volume, t + length - .02); g.gain.linearRampToValueAtTime(0, t + length);
  o.start(t); o.stop(t + length + .01);
}
export const beep = { read: () => note(1175, 0, .11, .6), ready: () => { note(880, 0, .09); note(1320, .13, .12); }, unsure: () => { note(330, 0, .14, .5, 'triangle'); note(262, .17, .2, .5, 'triangle'); } };

export function say(words, now = true) {
  const s = window.speechSynthesis; if (!s) return;
  if (now && (s.speaking || s.pending)) s.cancel();
  const u = new SpeechSynthesisUtterance(words); u.lang = 'en-US'; u.rate = 1.15; s.speak(u);
}
export function hush() { window.speechSynthesis?.cancel(); }
