# Signing a release

The release key stays with the owner. It is never put in this repository, in GitHub's settings or in a chat. GitHub builds the app
**unsigned**, and the owner signs it on their own computer.

Use the same key that signed the 1.0 APK if you have it. A phone accepts an update only from the same key. Its public fingerprint (SHA-256) is:

```
D1:1F:2E:42:C8:77:D4:5E:FB:25:EE:6E:47:03:3D:EC:82:5B:79:BD:D1:A5:A0:DA:84:D8:F7:8F:F2:0A:E7:76
```

## Find the key first

Look on your computer and in your backups for `BridgeScanAndDeal-release-key.zip`, or for a file ending in `.jks`, `.keystore` or `.p12`.
You also need its password and its alias (the key's name inside the file).

To check that you have the right file on Windows, open PowerShell and run this with your own path. It asks for the password.

```
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "C:\path\to\your-key-file"
```

It shows the alias, and the line that starts with `SHA256:` must match the fingerprint above. `keytool` comes with Android Studio and with Java,
so if the path differs on your computer, look for `keytool.exe` in the `bin` folder of either one.

## If the key can't be found

Make a new one on the computer, not on the phone. In Android Studio, the wizard below has a **Create new** button. Or in PowerShell:

```
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -keystore "$HOME\Documents\bridge-release-key.jks" -alias bridge -keyalg RSA -keysize 4096 -validity 10000
```

It asks for a password and a name. The name becomes part of every signed file, so anyone who has the app can read it.

**What a new key means for phones that have 1.0:** they refuse the new version as an update. On each phone:

1. In the app, use **Save file** or **Share file** for every set of boards you want to keep.
2. Uninstall the app. This deletes its boards and settings.
3. Install the new version, then open the saved files in it.

This happens once. Later versions signed with the new key update normally. Replace the fingerprint in this file when you change the key.

**Keep the key safe.** Store a copy of the key file somewhere other than this computer, and the password in a password manager. Don't put
either one in this repository, in email or in a chat.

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
production. Otherwise Google makes a new key, and phones that have the 1.0 APK can't update from Play.
