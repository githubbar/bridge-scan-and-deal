# Bridge Scan and Deal for iPhone, 1.0

The same app as Bridge Scan and Deal 1.0 for Android, as a web app for the iPhone Home Screen (iOS 16.4 or later). It also runs in Chrome.

- `app/` is the finished app: put this folder on any https address. Nothing to build.
  - `logic.js`: cards, boards, PBN and LIN files, deciding when a card is read (from Decoder, HandCollector, HandLog, BoardFile, Library).
  - `reader.js`, `worker.js`, `cardnet.wasm`, `models/`: the card reader (from CornerDecoder, CardReader, FanReader, FrameOps).
  - `camera.js`, `sound.js`, `app.js`, `style.css`: camera, beeps and voice, the screens.
  - `sw.js`: keeps the app on the phone. Change VERSION there with every release, or phones keep the old one.
- `src/`: `build-reader.sh` compiles the reader (clang, wasm-ld); `export_models.py` converts the Android app's ONNX files.
- `test/`: `node --test test/logic.test.mjs` runs the unit tests. `e2e.mjs`, `e2e2.mjs` (Chrome) and `webkit.mjs` (WebKit) drive the whole app with pictures of cards in /tmp/sim, which are not included; `sim/make_deal.py` and `sim/make_fans.py` made them, with the training code in `source/card-reader/ml` and `source/android/ml/fans` and fixed paths from the original machine. They also need Playwright, Chrome and WebKitWebDriver.

Differences from Android: no backup model for the Bridge2Math pack; the app cannot set screen brightness or shutter time; files are opened from inside the app; sharing and saving are one button.
