# Bridge Scan and Deal

A phone app for bridge. The phone lies face up on the table; its front camera reads cards held above it.

- **File to table:** open a board file (PBN or LIN), then an arrow and a voice say where to deal each card of a shuffled pack.
- **Table to file:** scan four fanned hands, or deal a shuffled pack, and get a board file (PBN).

Everything runs on the phone. No picture is sent or kept.

![Android screens](docs/android-screens.png)

The message about models on the "Deal a pack" screen came from the drawing tool, not the app.

## Status

| | Tested on a phone | Tested on a PC |
|---|---|---|
| Card reading (test versions 0.7 and 0.8) | Pixel 9: 134 cards at 15-20 cm, none missed or wrong. About half missed at 10 cm. Fans worked. | Yes |
| Android 1.0 | **Not yet** | 25 unit tests; both directions with simulated readings |
| Android 1.1 (for Google Play) | OnePlus 13: reading fanned hands and dealing worked. No accuracy measured; boards from a file not reported | The same unit tests. The release build opens every main screen on an Android 16 emulator, with no cards in view |
| iPhone 1.0 | **Not yet** | 20 unit tests; the whole app in Chrome and WebKit with simulated camera pictures |

GitHub builds the Android project and runs its unit tests on every change (`.github/workflows/android.yml`). The 1.0 APK was made another way
(`source/android-build-without-google/README.md`). The APKs that GitHub builds are only checks: they are not signed with the release key.

## Folders

| Folder | What it holds | Start with |
|---|---|---|
| `source/android/` | Android app, models, and training code of the fan and whole-card models | `HANDOFF.md`, then `app-source/` |
| `source/iphone-web/` | iPhone app (a web app), ready to publish from `app/`, with tests | `README.md` |
| `source/card-reader/` | BridgeCardReader, the base of all card reading, with its training code | `README.md` |
| `source/android-build-without-google/` | Scripts that made the 1.0 APK, kept as a record | `README.md` |
| `docs/` | Release notes, design, phone test log, screens | |

## Build the Android app

Needs JDK 17 or later and Android SDK 36.

```
cd source/android/app-source
./gradlew assembleDebug
./gradlew testDebugUnitTest --tests '*LogicTest' --tests '*BoardFileTest' --tests '*LibraryTest'
```

For a signed release build, see [`docs/signing-a-release.md`](docs/signing-a-release.md). The release key stays with the owner.

## Not in this repository

Some documents mention these files, because they were written for the full package:

- **Signing keys**, including the two test keys (`debug.keystore`, `test.keystore`). Without the owner's release key you can build the
  app, but phones that have 1.0 will not accept your build as an update.
- **The owner's recordings**, and the 57 small pictures cut from them for one test. That test,
  `presenceSeparatesCardsFromEmptyViewOnRealFrames` in `LogicTest`, is skipped when the pictures are missing.
- **Installers** and the older test versions (`install/`, `older/`).
- The generated training pictures and the downloaded card art. Scripts make or fetch them again.

## License

GNU General Public License, version 3: see `LICENSE`. Libraries and training art are listed in `THIRD-PARTY.md`.
