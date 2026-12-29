# Bridge Card Reader

Reads the rank and suit of a card held above the front camera of a phone lying on the table. It reads the printed corner indices only, so the centre of the card can be anything.

- `recognizer/` – Android library: camera, models, one event per card. This is the part to put in your dealing app.
- `app/` – small demo: shows the card in large print.
- `ml/` – how the models were trained and tested.
- `standalone/` – the same demo with no libraries at all; this is what `CardReader.apk` is built from.

## Run it

**Quickest: install `CardReader.apk`** (Android 8 or newer, 64-bit). Copy it to the phone, tap it, and allow installs from that app when asked. Or `adb install CardReader.apk`.

To build the Gradle project yourself, open the folder in Android Studio, connect the phone, press Run. From a terminal: `./gradlew :app:installDebug`.
Or push it to GitHub: the included workflow builds the APK and attaches it to the run.

Lay the phone face up, camera end away from you, and hold the card face down 8–18 cm above the camera with one corner index uncovered.

### About the APK

It uses Android's own Camera2 API in place of CameraX, and a small native engine (`standalone/native/cardnet.c`) in place of ONNX Runtime. The networks, the reading and tracking code and the screen are the same. `standalone/build.sh` rebuilds it on Ubuntu without Google's SDK. It is signed with the test key in `standalone/test.keystore`: fine for trying it out, not for the Play Store. The Gradle project itself has not been built yet.

## Use it in a dealing app

```kotlin
val recognizer = CardRecognizer(context, object : CardRecognizer.Listener {
    override fun onCard(card: Card) { showArrow(deal.seatFor(card)) }   // your PBN lookup
    override fun onHint(hint: Hint) { /* "Hold steady", "One card at a time" */ }
}, eachCardOnce = true)

recognizer.start(this)      // with the CAMERA permission granted
recognizer.reset()          // new board
recognizer.forget(card)     // undo
recognizer.stop()
```

- `eachCardOnce = true` makes each of the 52 cards fire once per board, so a card lingering in view cannot be dealt twice.
- `card.rank.pbn` and `card.suit.pbn` give the PBN letters.
- When you deal, show the direction and not the card; otherwise the dealer learns the hands.
- The next card is often announced while the previous one is still sliding away. If that makes the arrow change too early for your dealers, delay the arrow by about 0.3 s.

## How it works

1. **Frame.** 1280 x 960 from the front camera. The Pixel 9's selfie camera has a 95° view, so a bridge card 13 cm away is about 500 px long and its index about 90 px high. Fixed-focus cameras also work if the index stays readable; the training images include that blur.
2. **Find corners.** A small network looks at the whole picture at 384 x 288 and returns each visible index with its size and direction, at any rotation.
3. **Read corners.** Each index is cut from the full-resolution frame, turned upright and read by a second network: 13 ranks, 4 suits, or "not an index". The suit under the rank tells 6 from 9.
4. **Decide.** A card counts after 3 frames at 80 % confidence or more. Two corners that agree support each other. While a card slides off the pack, the one already announced is ignored; if two new cards are visible, the app waits.

Light: the ceiling lamp is behind the card, so its face is in shadow. The screen stays white at full brightness to light it, and exposure and focus are set on the index itself.

## Test results

All of these ran through the app's own Kotlin code on a PC. **Nothing has been tested on a phone yet.**

| Test | Result |
|---|---|
| Simulated deals: 6 full packs of a deck not used in training, 52 cards each, dealt from the bottom | 312 of 312 announced, 6 of 6 packs in the exact order, 0 missed, 0 wrong |
| Single frames, same unseen deck, 682 fully visible corners | 627 read at 80 % confidence or more, none of them wrong; the rest were not found or not confident |
| 670 photos of cards from a real Bicycle deck (9 to A) | 653 read correctly; 8 gave no confident answer; 9 also showed or gave another card. In those 9 the other card is a neighbour in the photo, or the photo's label is wrong |

The photo set labels ranks only. Suits were checked by eye on 200 of the 670, with no error found. The queen style of this deck was added to the training after a first run on these photos, so its result is a little optimistic. The photos were taken from above with a rear camera, not from below with a selfie camera.

The contents of the finished APK (its bytecode and x86-64 native library, fed with camera-format frames) were run through the same tests on a PC: 156 of 156 cards in 3 simulated deals, 0 missed, 0 wrong; and 653 of 670 photos, the same as before. The 64-bit ARM library that phones use gave the same numbers as the reference model under emulation.

## Limits

- English indices only: A 2–10 J Q K. Other letters (V D R, B D K) need retraining.
- The suit must be under the rank, as on normal cards.
- Beyond about 20 cm, or in strong blur, a corner may take more frames to be found.
- Glossy cards may mirror the white screen. If so, tilt the card slightly.
