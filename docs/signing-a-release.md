# Signing a release

The release key stays with the owner. It is never put in this repository, in GitHub's settings or in a chat. GitHub builds the app
**unsigned**, and the owner signs it on their own computer.

## The release key

Versions from 1.1 on are signed with a key made on 29 December 2026. The key that signed the 1.0 APK was not found.
The public fingerprint (SHA-256) of the new key is:

```
27:2C:4B:0B:02:95:DF:DB:50:FB:51:8E:07:13:26:1A:C5:2E:5C:BB:23:EA:A4:FF:1C:39:32:14:71:EF:AF:82
```

A phone accepts an update only from the same key, so every later version needs this one. To check a key file on Windows, open PowerShell and
run this with your own path. It asks for the password, and the line that starts with `SHA256:` must match.

```
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "C:\path\to\your-key-file"
```

`keytool` comes with Android Studio and with Java. If the path differs on your computer, look for `keytool.exe` in the `bin` folder of either one.

**Keep the key safe.** Store a copy of the key file somewhere other than this computer, and the password in a password manager. Don't put
either one in this repository, in email or in a chat. If this key is lost too, phones can't update again.

## Phones that have 1.0

They refuse 1.1 as an update, because the key is different. On each phone, once:

1. In the app, use **Save file** or **Share file** for every set of boards you want to keep.
2. Uninstall the app. This deletes its boards and settings.
3. Install 1.1, then open the saved files in it.

Later versions then update normally.

## Sign with Android Studio (easiest, the same on Windows and Mac)

1. Open `source/android/app-source` in Android Studio.
2. Choose **Build > Generate Signed App Bundle or APK**.
3. Choose **APK** for a file to install on a phone, or **Android App Bundle** for the file Google Play wants.
4. Point it at the key file, type the passwords, choose **release**, and finish.

Android Studio asks for the key each time, so no password has to be saved in the project.

## From a command line

Instead of the wizard, put a file named `keystore.properties` in `source/android/app-source`. Git ignores it.

```
storeFile=C:/path/to/your-key-file
storePassword=...
keyAlias=...
keyPassword=...
```

On Windows, write the path with forward slashes, as above. Then run `./gradlew assembleRelease bundleRelease`
(`.\gradlew.bat assembleRelease bundleRelease` on Windows). The files are in `app/build/outputs/apk/release` and `app/build/outputs/bundle/release`.

## Signing the files that GitHub built

Download `unsigned-release` from the newest green run under **Actions > Android build**. `apksigner` comes with Android's build-tools
(on Windows, `%LOCALAPPDATA%\Android\Sdk\build-tools\<version>\apksigner.bat`) and `jarsigner` with a Java development kit. Both ask for the password.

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
production. Otherwise Google makes a new key, and phones that got 1.1 as an APK can't update from Play.
