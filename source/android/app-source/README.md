> This project now builds **Bridge Scan and Deal 1.0**. See section 0 of `HANDOFF.md`. The text below was written for the test app Card Scan and describes some screens that were removed.

# Card Scan

## Live recognition (version 0.7)
- Corner reading comes from the BridgeCardReader project (package `org.bridgecards.recognizer`, `corner_*.onnx`), which was
  trained on many deck designs. That project was made by Claude for the owner; see `HANDOFF.md`, section 8.
- **Try cards**: beeps and shows the rank and suit of any card. Nothing is saved.
- **Deal four hands**: an arrow and a voice say where each card goes, either in turn or to hands the app chose at random.
  Card faces stay hidden until the end, and the camera picture is never shown. Hands are saved (`live.csv`, plus `deal.pbn`
  when all 52 are logged). `pictures/` holds a half-size photo of the moment each card was read.
- **Deal boards from a file**: PBN or LIN hand records. Pick a board, shuffle any deck, and an arrow sends each card to its
  seat. The list never shows cards.
- **Read fanned hands**: one hand of 13 at a time, front or back camera. Uses `fan_*.onnx`, the corner models further trained on
  simulated fans (scripts in the handoff's `ml/fans/`). `FanTest` scores pictures of fans.
- "Deck: any other" uses the corner models only. The whole-card model knows one Bridge2Math deck.
- Recognition runs on the phone. `Recognizer.kt` mirrors the training code; `ReplayTest` replays a recorded deal through it:
  `REPLAY_VIDEO=deal.mp4 REPLAY_TRUTH="AD AS ..." ./gradlew testDebugUnitTest --tests '*ReplayTest' --rerun` (needs ffmpeg; without `--rerun`, Gradle may repeat a cached result).

# Recording tests (Phase 0)

Answers one question: can this phone's selfie camera read a playing card held face down above it?
Everything stays on the phone unless you export it. The app has no internet permission.

## Run the tests
1. For the 52-card scan only, sort the deck: spades A down to 2, then hearts, diamonds, clubs. A♠ is on top of the face-down deck.
2. Turn media volume up and lay the phone flat, screen up.
3. **Scan all 52 cards** at 8, 12 and 16 cm. Hold each card over the camera when it is called, and take it away after two beeps. The app detects the card and waits for it.
4. Tap each result to review it. You judge readability; every card starts as "not checked".
5. **Record a practice deal**: deal a shuffled deck around the table at normal speed. Try the 1/250 s shutter first, then 1/500 s.
6. **Export new tests** (skips tests already exported) or **Export everything**.

Card detection means "something steady covers part of the view": a bare hand can trigger it. If the phone moves or
the lights change, tap Pause, then Resume, so that it re-learns the empty view.

## Go / no-go
- Go: all 52 readable at one height, and every dealt card has at least 3 readable video frames.
- Fix and retest: blurry at every height (try a clip-on close-up lens), or smeared only while dealing
  (deal slower, add light, or use a faster shutter).
- No-go: still unreadable with a lens and good light.

## Export contents
- `camera-report.txt`: lens, focus and shutter details
- `*-cards-NNcm/`: `CODE_n.jpg` (suit then rank: `HT_3.jpg` is the ten of hearts, frame 3), `frames.csv`, `checked.csv`.
  If a card was redone, use its last rows in `frames.csv`.
- `*-deal-SEAT/`: `deal.mp4`, `exposure.csv` and `deal.csv` (receiving seat of each card in order, assuming no misdeal)

Exposure values are the camera's latest reading when a frame was saved, so they are approximate.

## Build
Open in Android Studio, or run `./gradlew assembleDebug`. A build from another computer has a different debug
key, so uninstall the supplied APK first (export your results before that).

## Tests
Unit tests (`LogicTest`, `LiveLogicTest`, `BoardFileTest`), recording replays (`ReplayTest`, `FanTest`) and on-device tests
(`DealScreensTest`, `ModelSpeedTest`) are described in `HANDOFF.md`, next to this folder.
