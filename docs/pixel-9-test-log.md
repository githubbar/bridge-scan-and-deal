# Card Scan 0.7 on Pixel 9: test log

27 December 2026, Android 17. Reported by the owner from the phone.

## Camera
- Front camera: autofocus, nearest focus about 20 cm. 2.74 mm, f/2.2. Manual shutter: yes. ISO 52 to 5000. Largest live frame 3440x2448.
- The first camera report said "not reported (probably fixed)". That was an app flaw: `CameraReport.build` runs in `MainActivity.onCreate`, before the camera permission is granted, and Android hides the focus distance until then. The OnePlus 13 "fixed focus" result may have the same cause and should be rechecked.

## Try cards (15 frames/s, 1200x1600, 1/250 s)

| Test | Asked for | Missed |
|---|---|---|
| Slow, 15-20 cm | 15 cards | 0 |
| Dealing speed, 15-20 cm | 15 cards | 0 |
| Slow, about 10 cm | 5 cards | about half |

No card was read wrongly; the only errors were misses. Deck setting: "any other", so the corner reader worked alone, without the whole-card backup model.

The deck was not the Bridge2Math deck, so this is the first test on a second real deck. Not yet reported: its brand, and the lighting.

## Deal four hands (52 cards, "any other", asked for 15-20 cm)
- Cards shown twice: 0. Wrong cards or seats: none.
- Waiting for the beep slows dealing by about 0.3 s (understood as per card; not confirmed). The owner finds it okay, but would like it a bit faster.

## Read fanned hands
- "Worked fine" on a deck other than Bridge2Math. Not yet reported: which camera, cards found out of 13, and ms per picture.

## Working conclusions
- 134 cards at 15-20 cm with no miss and no wrong read: 30 in Try cards and 52 in a deal with 0.7, 52 in a deal with 0.8.
- On this phone, hold cards 15-20 cm above the camera (about two card lengths), not 8-12 cm.
- Autofocus keeps up at 15-20 cm. The cause of the misses at 10 cm is not known; it is closer than the lens can focus.

## Ideas, not done
- Lock the focus at the nearest distance during a deal. May help below 15 cm.
- Show the recommended height in the app, based on the phone's nearest focus.

## Next
- Version 0.8 (beep before the photo is saved, 1280x960 frames and less color conversion with "any other", corrected camera report) runs on the Pixel 9 at about 28 frames/s on average, up from 15 in version 0.7.
- Full pack dealt with 0.8: all cards and seats right, and the beep feels quicker. Speed tuning is done for now.
- Deal boards from a file (0.8, Board 1 of `sample-boards.pbn`): the file opened, all four hands matched, the arrows were easy to follow. The owner wants each arrow drawn closer to the side the card goes to.
- Version 0.9 (made 27 December, not yet run on a phone) draws each arrow against the edge the card goes to.
- Release version requested on 27 December: focus on appearance and functionality; easy both ways between board files and real cards; green cloth background.
- Not yet tried: a real club or Bridge Base file.
- Record a practice deal (52 cards).
