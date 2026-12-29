// The camera and the workers that read its pictures. The picture is never shown, kept or sent.

/** Runs one of the two readers ("corner" or "fan") in the background. */
export class Reader {
  constructor(kind, count, onResult, onError) {
    this.free = []; this.workers = [];
    this.ready = Promise.all(Array.from({ length: count }, () => new Promise((ok, fail) => {
      const w = new Worker(new URL('worker.js', import.meta.url), { type: 'module' }); this.workers.push(w);
      w.onerror = e => fail(new Error(e.message || 'the reader did not load'));
      w.onmessage = ({ data }) => {
        if (data.ready) { this.free.push(w); ok(); return; }
        if (data.error) { fail(new Error(data.error)); if (this.free.length < count && !this.free.includes(w)) this.free.push(w); onError(data.error); return; }
        this.free.push(w); onResult(data);
      };
      w.postMessage({ kind });
    })));
  }
  get idle() { return this.free.length > 0; }
  submit(p) { this.free.pop().postMessage(p, [p.rgba]); }
  close() { for (const w of this.workers) w.terminate(); this.free = []; }
}

export class Camera {
  constructor() {
    // Safari only delivers pictures to a video that is part of the page.
    this.video = Object.assign(document.createElement('video'), { playsInline: true, muted: true, autoplay: true, className: 'camera' });
    this.video.setAttribute('playsinline', ''); this.video.setAttribute('muted', ''); this.video.setAttribute('aria-hidden', 'true');
    this.canvas = document.createElement('canvas'); this.g = this.canvas.getContext('2d', { willReadFrequently: true });
    this.closed = false; this.onFrame = null;
  }

  /** [long]: the longest side of the pictures handed on. Resolves when the first picture is there. */
  async open(front, w, h, fps, long) {
    if (!navigator.mediaDevices?.getUserMedia) throw new Error(window.isSecureContext ? 'This browser gives web apps no camera.' : 'The camera only works from an address that starts with https.');
    this.stop(); this.front = front; this.long = long; document.body.append(this.video);
    let stream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({ audio: false, video: { facingMode: front ? 'user' : 'environment', width: { ideal: w }, height: { ideal: h }, frameRate: { ideal: fps } } });
    } catch (e) {
      throw new Error(e.name === 'NotAllowedError' ? 'The camera reads the cards. Allow it for this app, then open this page again.'
        : e.name === 'NotFoundError' ? `No ${front ? 'front' : 'back'} camera was found.` : `The camera did not start: ${e.message || e.name}`);
    }
    if (this.closed) { stream.getTracks().forEach(t => t.stop()); return; }
    this.stream = stream; this.track = stream.getVideoTracks()[0]; this.video.srcObject = stream;
    this.video.play().catch(() => {});
    if (!await this.firstPicture(5000)) throw new Error('The camera gives no picture. Close the app completely, then open it again.');
    this.loop();
  }

  firstPicture(ms) {
    return new Promise(done => {
      const end = performance.now() + ms, look = () => this.closed || this.video.readyState >= 2 && this.video.videoWidth ? done(true) : performance.now() > end ? done(false) : setTimeout(look, 40); look();
    });
  }

  /** Calls onFrame once per new picture. Some versions of WebKit never announce new pictures; after half a second of silence a clock takes over. */
  loop() {
    const v = this.video, id = this.turn = (this.turn ?? 0) + 1, over = () => this.closed || id !== this.turn;
    let last = performance.now(), clock = !v.requestVideoFrameCallback;
    const told = () => { if (over()) return; last = performance.now(); clock = false; this.onFrame?.(); v.requestVideoFrameCallback(told); };
    const tick = () => {
      if (over()) return; const now = performance.now();
      if (clock ? now - last >= 32 : now - last > 500) { clock = true; last = now; this.onFrame?.(); }
      requestAnimationFrame(tick);
    };
    if (!clock) v.requestVideoFrameCallback(told); tick();
  }

  /** The current picture on its long side, as the reader expects it. A portrait picture is turned by a quarter; the reader does not mind. */
  grab() {
    const v = this.video, vw = v.videoWidth, vh = v.videoHeight; if (!vw || !vh) return null;
    this.turned = vh > vw;
    const lw = Math.max(vw, vh), sw = Math.min(vw, vh), k = Math.min(1, this.long / lw, 1200 / sw), w = Math.round(lw * k), h = Math.round(sw * k);
    if (this.canvas.width !== w || this.canvas.height !== h) { this.canvas.width = w; this.canvas.height = h; }
    if (this.turned) { this.g.setTransform(0, 1, -1, 0, w, 0); this.g.drawImage(v, 0, 0, h, w); } else { this.g.setTransform(1, 0, 0, 1, 0, 0); this.g.drawImage(v, 0, 0, w, h); }
    return { rgba: this.g.getImageData(0, 0, w, h).data.buffer, w, h, t: performance.now() };
  }

  /** A place in the picture handed on, as the person holding the phone sees it: 0 to 1 from the left and from the top. */
  place(x, y) { const [px, py] = this.turned ? [y, 1 - x] : [x, y]; return [this.front ? 1 - px : px, py]; }

  get live() { return this.track?.readyState === 'live' && !this.track.muted; }
  get report() {
    const s = this.track?.getSettings?.() ?? {};
    return `${this.track?.label || 'Camera'}: ${this.video.videoWidth} x ${this.video.videoHeight}${s.frameRate ? `, ${Math.round(s.frameRate)} pictures a second offered` : ''}`;
  }
  stop() { this.turn = (this.turn ?? 0) + 1; this.stream?.getTracks().forEach(t => t.stop()); this.stream = null; this.video.srcObject = null; this.video.remove(); }
  close() { this.closed = true; this.stop(); }
}
