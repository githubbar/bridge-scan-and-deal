# Training and testing the recognizer

    pip install torch onnx onnxruntime opencv-python numpy pillow scikit-image scikit-learn
    # rsvg-convert (librsvg2-bin) and fontconfig must be installed; more fonts = more variety

Put the card art in `decks/` (or set `DECKS`): `vector-playing-cards` (github.com/notpeter), `SVG-cards` (github.com/htdebeer, LGPL-2.1),
`npm/node_modules/deck-of-cards` (npm), `letele/*.svg` (the @letele/playing-cards npm package exported to SVG; used for testing only) and `ocv` (OpenCV's sample photos, used as backgrounds and custom card art). None of this art is in the app.

    mkdir data
    for s in 11 12 13; do python3 gen.py det 4000 $s 0 data/det$s; done
    for s in 31 32 33; do python3 gen.py cls 32000 $s 0 data/cls$s; done
    for s in 35 36; do STROKE_P=.8 python3 gen.py cls 32000 $s 0 data/cls$s; done
    STROKE_P=1 QP=.4 python3 gen.py cls 32000 37 0 data/cls37
    python3 gen.py cls 8000 41 1 data/clh; python3 gen.py cls 6000 42 0 data/clv      # unseen deck / fresh custom decks
    python3 train_det.py 8 && python3 train_cls.py 12
    python3 export.py ../recognizer/src/main/assets
    python3 export_native.py ../standalone/assets          # for the standalone APK

The shipped classifier was trained in three stages as data was added, so a fresh run gives similar, not identical, weights.

## Adapting it to your own deck

This is the most useful next step if you have a fixed set of club cards. Either add the deck's artwork as another `real_deck` in `cards.py`,
or cut 64 x 48 crops from real frames, label them, save them as `data/cls90_x0.npy` / `data/cls90_y0.npy`, copy `cls.pt` to `cls_start.pt`
and run `python3 train_cls.py 3 0.0015`.

## Testing the app's own Kotlin on a PC

`harness/Harness.kt` feeds raw frames through the same reader and tracker classes that the app uses. Compile it together with
`Card, Frame, CornerDecoder, CardReader, CardTracker` from `../recognizer` into `harness/h.jar` (kotlinc `-include-runtime`), then:

    python3 simtest.py still ../recognizer/src/main/assets 600    # unseen deck
    python3 simtest.py deal  ../recognizer/src/main/assets 6      # simulated dealing of whole packs
    python3 simtest.py real  ../recognizer/src/main/assets        # real photos: clone EdjeElectronics' TensorFlow card dataset into decks/
