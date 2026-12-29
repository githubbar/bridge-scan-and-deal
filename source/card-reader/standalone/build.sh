#!/bin/sh
# Builds CardReader.apk without Gradle, Google's SDK or any library download.
#   sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java dexdump proguard-cli clang lld zip default-jdk
#   KOTLIN_HOME = unpacked kotlin-compiler-1.9.25.zip from github.com/JetBrains/kotlin/releases. Use 1.9, not 2.x:
#   the 2.x standard library contains lambdas that Ubuntu's dex compiler passes through and Android cannot run.
set -e
cd "$(dirname "$0")"
K=${KOTLIN_HOME:?set KOTLIN_HOME}; AND=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
O=${OUT:-build}; mkdir -p $O; O=$(cd $O && pwd); W=$(mktemp -d $O/work.XXXXXX)
mkdir $W/gen $W/r $W/apk
sh native/build.sh $W/apk/lib
aapt package -f -m -J $W/gen -M AndroidManifest.xml -S res -A assets -I $AND --rename-manifest-package org.bridgecards.reader \
  --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 0.1 -F $W/base.apk
javac -nowarn --release 8 -d $W/r $(find $W/gen -name '*.java') 2>/dev/null
R=../recognizer/src/main/kotlin/org/bridgecards/recognizer
$K/bin/kotlinc src/org ../app/src/main/kotlin/org/bridgecards/demo/CardView.kt $R/Card.kt $R/Frame.kt $R/CornerDecoder.kt $R/CardReader.kt $R/CardTracker.kt \
  -no-jdk -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline -no-stdlib -cp $AND:$W/r:$K/lib/kotlin-stdlib.jar -d $W/app.jar
# keep all of our code, drop the library parts nobody calls
# (java.lang.Float: hashCode(float) came with API 24; the framework jar is API 23 and the app needs 26)
proguard -injars $W/app.jar:$W/r -injars "$K/lib/kotlin-stdlib.jar(kotlin/**.class,org/**.class)" -libraryjars $AND -outjars $W/small.jar \
  -dontobfuscate -dontoptimize -dontpreverify -dontwarn 'kotlin.**,org.jetbrains.annotations.**,java.lang.Float' -dontnote '**' -keep 'class org.bridgecards.** { *; }' >$W/proguard.log 2>&1 || { cat $W/proguard.log; exit 1; }
dalvik-exchange --dex --min-sdk-version=26 --output=$W/apk/classes.dex $W/small.jar
if dexdump -d $W/apk/classes.dex | grep -qE 'invoke-(custom|polymorphic)'; then echo 'dex has instructions Android cannot run'; exit 1; fi
cp $W/base.apk $W/u.apk
(cd $W/apk; zip -q -r $W/u.apk classes.dex lib)
zipalign -f 4 $W/u.apk $W/a.apk
[ -f test.keystore ] || keytool -genkeypair -keystore test.keystore -storepass android -keypass android -alias test -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Card Reader test key"
apksigner sign --ks test.keystore --ks-pass pass:android --min-sdk-version 26 --out $O/CardReader.apk $W/a.apk
echo "built $O/CardReader.apk"
