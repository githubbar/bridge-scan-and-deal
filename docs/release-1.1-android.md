# Bridge Scan and Deal 1.1

Made 29 December 2026 for Google Play.

## Installing it over 1.0
**1.1 can't update 1.0.** It is signed with a new key, because the 1.0 key was not found. On each phone, once:

1. In 1.0, use **Save file** or **Share file** for every set of boards you want to keep.
2. Uninstall 1.0. This deletes its boards and settings.
3. Install 1.1, then open the saved files in it.

## What changed
- Follows Google Play's current rules: Android 16 as the target, 16 KB memory pages (OpenCV 4.12.0 instead of 4.9.0), an app bundle, and smaller code.
- Settings has links to the privacy policy and the source code, and the full licenses.
- New icon: the king of hearts behind a spade card.
- Card reading models and dealing are the same as in 1.0.

## What was tested
- On GitHub: the unit tests, and every main screen of the release build on an Android 16 emulator, with no cards in view.
- On a PC: the old and new OpenCV gave identical card cut-outs for 60 made-up pictures.
- On a phone: the owner installed the signed APK on 29 December 2026 and tried it on a OnePlus 13. Reading fanned hands and dealing both worked. No accuracy was measured, and dealing boards from a file was not mentioned.

## Worth trying on each phone
- Read cards with "Try reading cards", 15 to 20 cm above the phone, with both settings of "Your pack".
- Deal a pack, scan hands with each camera, and deal a board from a file.
- Open saved 1.0 boards in 1.1.
- The links in Settings.
