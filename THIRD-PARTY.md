# Third-party parts

The app's own code is under the GNU General Public License, version 3 (see `LICENSE`).

## BridgeCardReader

`source/card-reader`, and the code and models taken from it, are not third-party work: they were made for this project's owner with
Claude's help. They are covered by `LICENSE` like the rest.

## Libraries the Android app downloads when it is built

| Library | License | Fits GPL version 3 |
|---|---|---|
| OpenCV 4.12.0 | Apache 2.0 | Yes |
| ONNX Runtime 1.22.0 | MIT | Yes |
| AndroidX (CameraX, Activity, Core) and Kotlin | Apache 2.0 | Yes |

The app shows these licenses in full under Settings, Licenses (`source/android/app-source/app/src/main/assets/licenses`).
Update those files when a library version changes.

Used only for tests, and not part of the app: JUnit 4 (EPL 1.0), Robolectric (MIT), OpenPnP's OpenCV build (BSD).

## Card art used to train the models

None of this art is in this repository or in the app. `source/android/ml/fetch_decks.sh` downloads most of it.

| Art | License |
|---|---|
| notpeter/vector-playing-cards | Public domain, or WTFPL |
| htdebeer/SVG-cards | LGPL 2.1 (can be combined with GPL version 3) |
| deck-of-cards (npm) | MIT |
| @letele/playing-cards (npm), used for testing only | CC0 1.0 |
