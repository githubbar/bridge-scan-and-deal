# Signing a release

The release key stays with the owner. It is never put in this repository, in GitHub's settings or in a chat. GitHub builds the app
**unsigned**, and the owner signs it on their own computer.

Use the same key that signed the 1.0 APK. A phone accepts an update only from the same key. Its public fingerprint (SHA-256) is:

```
D1:1F:2E:42:C8:77:D4:5E:FB:25:EE:6E:47:03:3D:EC:82:5B:79:BD:D1:A5:A0:DA:84:D8:F7:8F:F2:0A:E7:76
```

## With Android Studio (easiest)

1. Open `source/android/app-source` in Android Studio.
2. Choose **Build > Generate Signed App Bundle or APK**.
3. Choose **APK** for a file to install on a phone, or **Android App Bundle** for the file Google Play wants.
4. Point it at the key file, type the passwords, choose **release**, and finish.

Android Studio asks for the key each time, so no password has to be saved in the project.

## From a command line

Instead of the wizard, put a file named `keystore.properties` in `source/android/app-source`. Git ignores it.

```
storeFile=/full/path/to/the/key/file
storePassword=...
keyAlias=...
keyPassword=...
```

Then run `./gradlew assembleRelease bundleRelease`. The files are in `app/build/outputs/apk/release` and `app/build/outputs/bundle/release`.

## Signing the files that GitHub built

Download `unsigned-release` from the newest green run under **Actions > Android build**. `apksigner` comes with Android's build-tools
and `jarsigner` with Java. Both ask for the password.

```
apksigner sign --ks KEYFILE --out BridgeScanAndDeal.apk app-release-unsigned.apk
jarsigner -keystore KEYFILE -signedjar BridgeScanAndDeal.aab app-release.aab KEYALIAS
```

## Check the result

```
apksigner verify --print-certs BridgeScanAndDeal.apk
```

The SHA-256 digest must match the fingerprint above (it is printed without colons).

## The first upload to Google Play

Google Play signs the copies it sends to phones. In Play Console, choose to use your own key for this before open testing or
production. Otherwise Google makes a new key, and phones that have the 1.0 APK can't update from Play.
