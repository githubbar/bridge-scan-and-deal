// Stands in for the camera: plays pictures through a canvas, upright like an iPhone held in portrait.
window.__sim = { on: false, n: 0, at: 0, get: null, w: 960, h: 1280 };
window.__keep = navigator.mediaDevices; Object.defineProperty(window.__keep, 'getUserMedia', { configurable: true, value: async c => {
  const s = window.__sim, v = document.createElement('canvas'); s.asked = c; v.width = s.w; v.height = s.h; const g = v.getContext('2d'); let tick = 0; const ready = new Map();
  const blank = () => { g.fillStyle = '#26282a'; g.fillRect(0, 0, s.w, s.h); g.fillStyle = `rgb(${40 + tick % 3},42,44)`; g.fillRect(0, 0, 40, 40); }; blank();
  const load = i => { if (i < s.n && !ready.has(i)) ready.set(i, fetch(s.get(i)).then(r => r.blob()).then(createImageBitmap)); };
  clearInterval(s.timer); s.timer = setInterval(async () => { tick++; if (!s.on || s.at >= s.n) { blank(); return; } const i = s.at++; for (let k = 0; k < 12; k++) load(i + k); const p = await ready.get(i); ready.delete(i); g.drawImage(p, 0, 0, s.w, s.h); p.close(); }, s.every ?? 33);
  return v.captureStream(30);
} });
