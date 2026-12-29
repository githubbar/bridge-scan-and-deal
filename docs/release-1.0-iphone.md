# Bridge Scan and Deal 1.0 for iPhone

Made 28 December 2026. A web app that friends add to the iPhone Home Screen. Not yet run on an iPhone.

## Why a web app
- A native iPhone app must be built with Apple's tools (a Mac or a paid cloud build) and needs the $99 a year Apple membership to share it with friends. A web app needs neither.
- The owner has not said whether a Mac, an iPhone or the membership is available. A native app remains possible; the reading engine (`cardnet.c`), logic and tests can be reused.

## What it is
- `install/BridgeScanAndDeal-iPhone-1.0.zip`: the finished site. Put it on any https address, nothing to build. `source/iphone-web/`: the same plus source and tests.
- Needs iOS 16.4 or later. Also runs in Chrome on Android. Works offline after the first visit.
- Same screens, files (PBN and LIN in, PBN out), arrows, voice and card reader as Android 1.0.

## Differences from Android
- No Bridge2Math backup model.
- Cannot set the screen brightness or the shutter time: turn the brightness up by hand.
- Board files are opened from inside the app, not by tapping them in Mail. Sharing and saving is one button.
- Each phone keeps its own boards; removing the app removes them.

## Checked on a PC
- Reader: 487 of 487 corner readings identical to the Android reader on 416 pictures.
- Fans from an unseen deck: 10 of 12 hands finished, none wrong, 2 unfinished after 14 looks.
- Whole app in Chrome and in WebKit (Safari's engine, Linux version) with simulated camera pictures: 52 of 52 cards to the right seat, four fans right. Chrome only: recording a pack, saving and sharing, working offline.

## To test on an iPhone
- Camera starts from the Home Screen icon; beep and voice with the ring switch off; reading distance; speed (Settings, Camera shows pictures a second).
- iPhone 13 and earlier have a fixed-focus front camera; later ones were reported to have autofocus.

## For the next release
- Change VERSION in `sw.js`, or phones keep the old version.
