# Third-party parts

The app's own code is under the GNU General Public License, version 3 (see `LICENSE`).

## BridgeCardReader: licence to be confirmed

`source/card-reader`, and the code and models taken from it (`org.bridgecards.recognizer` and `corner_*.onnx` in the Android app;
`cardnet.c`, `cardnet.wasm` and `corner_*.bin` in the iPhone app; the starting weights of the `fan_*` models), came without a licence file.
`source/android/HANDOFF.md`, section 8, says it was made by Claude for the owner of this project, not by a third party.
Until the owner confirms that, do not treat these parts as covered by `LICENSE`.

## Libraries the Android app downloads when it is built

| Library | Licence | Fits GPL version 3 |
|---|---|---|
| OpenCV 4.9.0 | Apache 2.0 | Yes |
| ONNX Runtime 1.22.0 | MIT | Yes |
| AndroidX (CameraX, Activity, Core) and Kotlin | Apache 2.0 | Yes |

Used only for tests, and not part of the app: JUnit 4 (EPL 1.0), Robolectric (MIT), OpenPnP's OpenCV build (BSD).

## Card art used to train the models

None of this art is in this repository or in the app. `source/android/ml/fetch_decks.sh` downloads most of it.

| Art | Licence |
|---|---|
| notpeter/vector-playing-cards | Public domain, or WTFPL |
| htdebeer/SVG-cards | LGPL 2.1 (can be combined with GPL version 3) |
| deck-of-cards (npm) | MIT |
| @letele/playing-cards (npm), used for testing only | CC0 1.0 |
