# Card Scan: handoff

State as of 27 December 2026: the first release version, **Bridge Scan and Deal 1.0**, described in the next section. Everything after it describes the test app Card Scan 0.7 to 0.9, which stays useful for recording test videos. Owner: Alex Leykin.
Everything you need except the owner's recordings is in this package.

> **Updated 28 December 2026 for the full handoff package.** Start with `README.md` at the top of the package: it has the current status. Sections 1 to 8 below were written for version 0.7; notes marked *Update* correct what has changed since. Test results from the Pixel 9 are in `docs/pixel-9-test-log.md`. The iPhone version is in `source/iphone-web`.

## 0. Bridge Scan and Deal 1.0

Application id `com.leykin.bridgescan`, so it installs beside Card Scan. The code package is still `com.leykin.cardscan`.

What the owner decided: green cloth only behind the hands and only when asked to show them, white everywhere else (the screen lights
the cards); an APK for himself and friends for now, not Google Play; cards to file by fans or by dealing a shuffled pack; the name.

| Screen | Code |
|---|---|
| Home: open a board file, scan hands, deal a pack, list of board sets | `MainActivity` |
| A set of boards: deal the next one, share, save, add, rename, renumber, delete | `BoardsActivity`, `Library`, `BoardFile` |
| Dealing: from a file, recording a pack, or practice | `LiveActivity`, `ArrowView`, `Decoder` |
| Scanning four fanned hands | `FanActivity`, `FanReader`, `HandCollector` |
| Hands on cloth; swap two cards; finish an incomplete reading by hand | `HandsActivity`, `Cloth` |
| Settings, privacy, camera report | `SettingsActivity`, `Prefs` |

- Every set is one PBN file plus a small `.info` file (name, which boards were dealt) in the app's private storage. Export writes PBN
  only. Bidding, results and names in an opened file are not kept.
- A board read from cards gets the next free number in its set, with the standard dealer and vulnerability for that number.
- No pictures are stored. The recorders, picture logs and test export of Card Scan were left out; use 0.9 for them.
- Recognition models, thresholds and the camera setup are the same as in 0.9. OpenCV now loads only for the Bridge2Math pack.

How the APK was made: Google's servers were not reachable, so the code was compiled with Kotlin 2.1.21 against the libraries inside the
0.9 APK, the resources were rebuilt with apktool and aapt2, and the result was signed with the owner's new release key (kept outside
this folder). A normal `./gradlew assembleRelease` with a `keystore.properties` file should replace this. The Gradle project has not
been built since these changes. `ScreensTest` and `DealScreensTest` tested the old screens and were removed.

Tested on a PC, on the code inside the APK: 25 unit tests; both directions end to end with simulated card readings; every screen drawn
at Pixel 9 size, also with 30% larger text. **Not yet run on a phone**: camera, file picker, sharing and opening files from other apps.

## 1. What it is

An Android app for bridge. The phone lies face up on the table and its selfie camera reads cards passed face down above it. The
white screen lights the card. All recognition runs on the phone, and the app has no internet permission. The owner wants it for
research: logging hands and dealing known hands.

| Button | What it does | Main code |
|---|---|---|
| Try cards | Beeps, shows and speaks each card. Saves nothing. | `LiveActivity` (`DEAL` false) |
| Deal four hands | Reads each card, then an arrow and a voice say which seat gets it: in turn, or to random hands the app picks. Shows all hands at the end. | `LiveActivity`, `HandLog`, `HandsActivity` |
| Deal boards from a file | Opens PBN or LIN, lists the boards, then sends each card of a shuffled deck to its seat. | `BoardsActivity`, `BoardFile`, `LiveActivity` |
| Read fanned hands | Reads 13 fanned cards at once, one seat after another, front or back camera. | `FanActivity`, `FanReader`, `HandCollector` |
| Scan all 52 cards / Record a practice deal | Phase 0 recorders, still used to collect training data. | `CaptureActivity`, `ReviewActivity` |

## 2. What the owner asked for (keep these)

- Cards are read **as they are dealt around the table**, not one hand at a time. Fans are the separate, later feature.
- **Read the corner first.**
- One beep per recognized card. "Try cards" shows rank and suit in large type.
- Arrows show which way to deal. **Show the hands only at the end.**
- **Never show camera video of a card.** Live mode has no preview at all; the fan screen shows only dots where corners were read.
- Compass: the first version had the seats wrong for him. The person dealing now sits **South** by default, giving North up,
  West left, East right.
- Board files: read a competition format, then point an arrow for each card of a shuffled deck.
- Fans: an independent dealer shows each hand to the front or back camera; all 13 cards are read.
- He wants it to work with other decks, reusing existing models where possible.

My choices, not his, so change them freely: the "Cards: hidden/shown" switch, voice on by default (he wrote "0 is a +2", which I
read as "audio is a plus, too"; he did not confirm), the sound choices, "Fill in the last hand", and all thresholds.

## 3. Status: what is proven and what is not

The owner's phone is a OnePlus 13 (CPH2655, Android 17). Its selfie camera has fixed focus, so close cards are always slightly blurred.

*Update: the owner has since tested 0.7 and 0.8 on a Pixel 9: 134 cards at 15-20 cm with no miss and no wrong read, about 28 frames/s with 0.8, a board from a file, and fans ("worked fine"). 0.9 and 1.0 have not been run on a phone. The next paragraph is the state before those tests.*

**Never confirmed on a real phone:** frame rate, live accuracy, real fans, the back camera, and the file picker. The owner's only
feedback from using the app since live recognition was added is the compass complaint about version 0.6. Ask him first for:
1. the "frames/s" line in Try cards, and any misread card;
2. how many of 13 a real fan reaches with each camera, and "ms per picture".

Recordings, replayed through the app's own Kotlin code on a PC:

| Test | Result |
|---|---|
| Natural-speed deck (about 1.3 s per card), 30 and 15 frames/s | 52 of 52, right order, none wrong |
| Slow deck | 52 of 52, right order, none wrong |
| First full deck | 52 of 52, right order, none wrong |
| Natural-speed deck, whole-card model alone (single blind run) | 51 of 52, none wrong |
| Fans, **simulated**, every corner visible: this deck / a deck not in fan training | 97% / 96% of cards read per picture; 19 / 20 of 24 hands finished within 8 pictures; no wrong hands |

Read these with care:
- The rule that combines the two recognizers was tuned on the same three decks. **No untouched recording is left**; a fresh deal is
  the next fair test.
- The "right answers" are my own reading of the videos. Each deck came out as 52 unique cards, which is a strong check.
- All fan results come from drawn fans, not photos.
- "Any other deck" (corner models only) has only been tried on the owner's deck. The BridgeCardReader README reports good results on
  two others.

On an Android 9 emulator (640x480 camera): full deals, a board from a file and the fan screens passed with simulated card
readings; the live camera and the fan front camera each ran with the real models without errors, though with no cards in view.

## 4. How recognition works

**Live dealing** (`LiveActivity.analyze`, about 1600x1200 at 4:3, shutter fixed at 1/250 s):
1. `CornerReader` finds printed corner indices and reads them (`corner_detector.onnx`, `corner_classifier.onnx`). Works on any deck
   with English indices and the suit under the rank.
2. Only if no corner is clear and the deck is set to Bridge2Math, `Recognizer` finds the screen-lit card by color, straightens it
   and names it (`cards.onnx`). It rescues cards whose corner is under a thumb. It ignores frames that match the learned empty view.
3. `Decoder` logs a card after 3 agreeing frames (0.8 or more) within 400 ms, or 2 very clear ones on a slow phone. Cards are
   logged **in the order they first appeared**: the next card often peeks out of the pack early, and logging it first swaps two seats.

**Fans** (`FanReader`): the whole picture plus nine overlapping double-zoom sections, with separate fan-trained models
(`fan_*.onnx`). Overlapping readings of one spot are reduced to the most confident; without that, one corner became two cards.
`HandCollector` gathers votes over many pictures and accepts 13 steady cards.

**Seats:** `Direction.of(seat, sitting)` turns a seat into an arrow. `HandLog.plan` is null when dealing in turn, complete for a file
or random deal, and grows as fans are read.

**Codes:** models and `Decoder` write rank then suit (`QD`); `Card.code` in the app writes suit then rank (`DQ`).
`HandLog.fromModel` converts. Mixing these up is an easy mistake.

## 5. Folder guide

- `app-source/` Android project (Kotlin, plain Views, CameraX, OpenCV, ONNX Runtime). `README.md` covers use and export formats.
  `org.bridgecards.recognizer` is code from BridgeCardReader.
- `ml/` whole-card model; `ml/fans/` fan models. Both include trained weights.
- *Update:* BridgeCardReader, with its own training code, is now in `source/card-reader`. Version 0.7, with the older copy it used, is in `older/CardScan-handoff-0.7.zip`; other versions are beside it.
- `samples/sample-boards.pbn` three practice boards.
- `signing/debug.keystore` the debug key of every APK so far (standard Android debug passwords). Copy it to
  `~/.android/debug.keystore` before building, or the owner must uninstall the app and lose unexported data. Not for release. Bridge Scan and Deal uses a separate release key, which the owner keeps.

## 6. Build and test

JDK 17 or later, Android SDK 35, build-tools 35.0.0. Gradle wrapper 8.14.9, AGP 8.13.2, Kotlin 2.1.21.

```
cd app-source
./gradlew assembleDebug lintDebug
./gradlew testDebugUnitTest --tests '*LogicTest' --tests '*BoardFileTest' --tests '*LibraryTest'      # 25 tests in 1.0
```

Replay a recorded deal (needs ffmpeg and a 1200x1600 portrait video that ends on an empty view):
```
REPLAY_VIDEO=deal.mp4 REPLAY_TRUTH="AD AS KC ..." REPLAY_STEPS=1,2 ./gradlew testDebugUnitTest --rerun --tests '*ReplayTest'
```
- `REPLAY_STEPS=1,2` means 30 and 15 frames/s; `REPLAY_OTHER_DECK=1` uses corner models only. Results are in
  `app/build/test-results`. The true orders are in `ml/labels4.py` (A slow, B natural) and `ml/common.py` (`L`, first deck; X1 and
  X2 are jokers, leave them out).
- **Always pass `--rerun`.** Gradle does not notice changed environment variables and silently repeats the last result.
- `FANS="folder" ... --tests '*FanTest'` scores fan pictures; `ml/fans/maketest.py` makes them.

On a device: `./gradlew connectedDebugAndroidTest`; add `-Pemulator` for an x86_64 emulator. Without hardware acceleration one fan
picture took over 13 minutes, which looks like a hang but is not. Run those tests one at a time.

*Update: `ScreensTest` was removed in 1.0.* In 0.7 to 0.9, `ScreensTest` has **never run**: Maven Central refused the Robolectric Android image here. It fails for that reason, not a known bug.

## 7. Retraining

Python packages are in `ml/requirements.txt`. Everything ran on two CPU cores; a GPU would be much faster, but the scripts
are written for CPU.

**Recordings** are not included (about 500 MB, filmed in the owner's home). Ask him for the four ZIPs he exported on 25 December
and unpack each into its own folder under `ml/recordings/`, or set `CARDSCAN_DATA`:

| Folder | ZIP he sent | Contents |
|---|---|---|
| `exp1` | first `cardscan-phase0.zip` | 57 stills |
| `exp2` | second `cardscan-phase0.zip` | the same stills and two short deals (16:9) |
| `exp3` | `cardscan-all.zip` | `20261225-172720-deal-N`, first full deck |
| `exp4` | `cardscan-new.zip` | `20261225-201639-deal-N` slow deck, `20261225-202115-deal-N` natural speed |

Whole-card model, from `ml/`, in this order: `src2.py`, `train3.py 3000`, `neg.py`, `train4.py 700`, `export_whole.py <folder>`.
`stream.py exam` scores the natural-speed deck. `train3.py` and `train4.py` overwrite `net3.pt` and `net4.pt`, so back those up.
`Recognizer.kt` must stay in step with `common.seg` and `rect.rectcrop`.

Fan models: run `bash fetch_decks.sh`, then `hires.py` and `hiresB.py` in `ml/`. Then in `ml/fans/`: `makedata.py 101 1300`,
`makedata.py 102 1300`, `ft.py det`, `ft.py cls`, `export_fan.py <folder>`. Needs `rsvg-convert`, system fonts and about 3 GB of disk.
They start from BridgeCardReader's weights (`det.pt`, `cls.pt`).

To support a new deck, try "Deck: any other" first; it may need no training.

Checked on a clean copy: the app build, 19 unit tests, the natural-speed replay, both exports (they match the shipped models), and a
few steps of each training script. A full retrain from this copy has not been repeated.

## 8. Open issues, most important first

1. *Update: done for 0.7 and 0.8 on a Pixel 9.* Results for 1.0 on a phone are missing.
2. **Licensing.** *Update: BridgeCardReader was made by Claude for the owner, so no third party's permission is needed for it.* It has no
   license file. The fan training used public-domain card art, and
   suit shapes from SVG-cards (LGPL-2.1).
3. **Fans are trained on drawings.** The app saves a picture of a fan once 12 cards are found; collect those and retrain.
4. **Privacy.** *Update: 1.0 stores no pictures.* In 0.7 to 0.9, logged deals save a half-size photo per card in `pictures/`, which can show the room or a face. They leave the phone
   only through Export. There is no switch to turn this off, and the hands can be read from them.
5. The app cannot see a card dealt without being read. The dealer must wait for the beep; a missed card can be added afterwards.
6. *Update: fixed in 1.0.* Settings (seat, voice, deck) reset each time a screen opens.
7. Board files: PBN and LIN only, no PDF. Tested with hand-written samples, not real club files. If the dealer or vulnerability
   is missing, the standard value for the board number is used.
8. Lint reports 0 errors and 97 warnings, not reviewed.

Suggested first step: run 1.0 on a phone, with one real deal, one real fan and a real club file, then fix what those show.

## Changes in 0.8

- `LiveActivity`: the beep and arrow now come before the card's photo is saved, not after.
- `LiveActivity`: with "Deck: any other" the camera runs at 1280x960 (the size the corner models were trained on), and the color
  conversion is made only when a photo or the whole-card model needs it. With Bridge2Math the size stays 1600x1200.
- `MainActivity`: the camera report is rebuilt each time the screen opens. In 0.7 it was made before the camera was allowed, so it
  wrongly said "probably fixed". Recheck the OnePlus 13.
- Recognition models, thresholds and the three-frame rule are unchanged.

`CardScanTest-0.8.apk` was not built with Gradle, because Google's servers were not reachable. The app code was compiled with Kotlin
2.1.21 against the libraries inside the 0.7 APK, `classes3.dex` was swapped in, and the file was signed with the same debug key.
Its versionCode is still 7, so 0.7 can be installed over it without losing data; the source says 8. The 19 unit tests pass on the
code from that APK. It has not been run on a phone.

BridgeCardReader (section 8, item 2) was written by Claude for the owner in an earlier chat; it is not an unknown third party's work.
The SVG-cards note (LGPL-2.1 art used in training) still applies.

Pixel 9 results for 0.7 (reported by the owner): cards at 15-20 cm, 30 of 30 and one full deal of 52 with no miss or wrong read;
about half missed at 10 cm; reading fanned hands worked on a deck other than Bridge2Math.

## Changes in 0.9

- `ArrowView`, `LiveActivity`: each arrow is drawn against the edge the card goes to. The dealing screen has two arrow views: one above
  the seat name (across, left, right) and one below it (to the dealer, just above the buttons). Text and buttons keep their place.
- Built the same way as 0.8 (versionCode 7 in the APK, 9 in the source). Not yet run on a phone.

Pixel 9 results for 0.8 (reported by the owner): about 28 frames/s, up from 15; one full deal and Board 1 of `sample-boards.pbn`, all
cards and seats right.
