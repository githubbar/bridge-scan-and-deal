// Keeps the whole app on the phone, so it opens without a connection. Change VERSION with every release.
const VERSION = '1.0';
const FILES = ['./', 'style.css', 'app.js', 'logic.js', 'camera.js', 'sound.js', 'worker.js', 'reader.js', 'cardnet.wasm', 'manifest.webmanifest',
  'models/corner_detector.bin', 'models/corner_classifier.bin', 'models/fan_detector.bin', 'models/fan_classifier.bin',
  'icons/icon-180.png', 'icons/icon-192.png', 'icons/icon-512.png'];
const CACHE = 'bridge-scan-' + VERSION;

self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil((async () => {
  for (const k of await caches.keys()) if (k.startsWith('bridge-scan-') && k !== CACHE) await caches.delete(k);
  await self.clients.claim();
})()));
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET' || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith((async () => {
    const c = await caches.open(CACHE), hit = await c.match(e.request.mode === 'navigate' ? './' : e.request, { ignoreSearch: true });
    return hit ?? fetch(e.request);
  })());
});
