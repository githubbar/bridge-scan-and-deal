# Bridge Scan and Deal 1.0

First release version, made 27 December 2026. Not yet run on a phone. Earlier test results are in `pixel-9-test-log.md`.

## Decisions by the owner
- Name: Bridge Scan and Deal.
- For himself and friends for now, as an APK. Not Google Play yet.
- Green cloth only behind the hands, and only when he asks to see them. White everywhere else, because the screen lights the cards.
- Real cards to a file: scan each hand as a fan, or deal a shuffled pack.
- Main need: go easily from boards in a file to the table, and back.

## What it does
- **File to table:** opens PBN and LIN files (also from a file manager, mail or another app), keeps them as board sets, deals the next board, marks it as dealt and offers the next one.
- **Table to file:** scan four fanned hands or deal a pack; the result becomes the next numbered board, with the standard dealer and vulnerability. Save or share any set as PBN.
- **Corrections:** undo while dealing, finish an incomplete reading by hand, swap two cards in a saved board.
- **Privacy:** no internet access, no pictures kept.

## Good to know
- Application id `com.leykin.bridgescan`: installs beside Card Scan 0.9, which keeps the recorders for test videos.
- Signed with a new release key that the owner holds. Losing it means friends must uninstall before any update.
- Saved files hold the hands, board number, dealer and vulnerability. Bidding, results and names from an opened file are not kept.
- Card reading is the same as in 0.9.

## To test on the phone
- Opening, saving and sharing files; opening a PBN from mail or a file manager.
- A real club or Bridge Base file.
- Scan hands with each camera; Deal a pack; then open the saved file on another device.

## Before Google Play
- Build with Google's tools, a privacy policy, and a check of the training art licence (SVG-cards, LGPL).
