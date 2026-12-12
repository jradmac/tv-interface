#!/bin/bash
# Builds TV Home (onn home screen app) without Gradle. Needs: javac, aapt, dalvik-exchange, zipalign, apksigner, and an android.jar (API 33).
# Usage: ANDROID_JAR=/path/android.jar KEYSTORE=/path/tvhome.jks KS_PASS=... bash build.sh   (signing key is kept out of this public repo)
set -e
cd "$(dirname "$0")/app"; rm -rf ../out; mkdir -p ../out/classes
javac --release 8 -nowarn -classpath "$ANDROID_JAR" -d ../out/classes src/com/jradmac/tvhome/*.java
aapt package -f -M AndroidManifest.xml -S res -I "$ANDROID_JAR" -F ../out/u.apk
dalvik-exchange --dex --min-sdk-version=28 --output=../out/classes.dex ../out/classes
cd ../out && aapt add u.apk classes.dex >/dev/null && zipalign -f 4 u.apk a.apk
apksigner sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --out ../tvhome.apk a.apk && echo built ../tvhome.apk
