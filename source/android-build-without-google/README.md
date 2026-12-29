# How the Android 1.0 APK was made without Google's servers

Kept as a record. **For normal work use Android Studio or Gradle** (`source/android/app-source`). These scripts are not a one-step build: they hold fixed paths (`/home/claude/...`, `/tmp/...`) from the machine they ran on, and the last steps below were done by hand.

What was done: the app's Kotlin code was compiled with Kotlin 2.1.21 against the libraries inside an earlier Card Scan APK, turned into dex with Ubuntu's `dalvik-exchange`, put into the unpacked APK together with the new resources (apktool, aapt2), then aligned and signed (zipalign, apksigner).

- `comp.sh`, `build.sh`: compile and make the dex file. `-Xlambdas=class` matters: without it the dex can hold `invoke-custom`, which this route cannot ship safely.
- `utest.sh`: runs the 25 unit tests against the code from an APK.
- `pack.py`: swapped the code into the older test APKs (0.8 and 0.9).
- `tool/`: helpers that restore Kotlin information lost in an APK (`Fix`, `Add`) and check that every reference resolves (`Refs`).
- `screen-bench/`: draws the app's screens on a PC and runs both directions, file to table and table to file, with simulated card readings (`Drive.java`). The fonts it used (Roboto) are not included.
