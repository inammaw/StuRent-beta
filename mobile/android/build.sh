#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:=$ANDROID_HOME/platforms/android-35/android.jar}"
: "${TOOLS:=$ANDROID_HOME/build-tools/35.0.0}"
: "${KEYSTORE:?Provide an absolute path to a private PKCS12 keystore}"
: "${STORE_PASS:?Provide the signing password in the environment}"
mkdir -p build
work="$(mktemp -d "$PWD/build/work.XXXXXXXX")"
cp -R res "$work/"
cp ../../static/icon-512.png "$work/res/drawable/brand.png"
"$TOOLS/aapt2" compile --dir "$work/res" -o "$work/res.zip"
"$TOOLS/aapt2" link -o "$work/plain.apk" --manifest AndroidManifest.xml -I "$ANDROID_JAR" -A assets "$work/res.zip"
curl -fsSL https://dl.google.com/dl/android/maven2/androidx/browser/browser/1.8.0/browser-1.8.0.aar -o "$work/browser.aar"
echo "2d6167b33bf6a064c37501501543702349e850ac62c732d1efa4e71063675456  $work/browser.aar" | sha256sum -c -
unzip -p "$work/browser.aar" classes.jar > "$work/ipc.jar"
# Only use the stable AndroidX AIDL interfaces. The app needs no other support libraries.
zip -q -d "$work/ipc.jar" 'androidx/*' 'META-INF/*'
curl -fsSL https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar -o "$work/annotations.jar"
echo "97dc45afefe3a1e421da42b8b6e9f90491477c45fc6178203e3a5e8a05ee8553  $work/annotations.jar" | sha256sum -c -
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options \
  -bootclasspath "$ANDROID_JAR:$TOOLS/core-lambda-stubs.jar" -cp "$work/ipc.jar:$work/annotations.jar" -d "$work" Launcher.java
"$TOOLS/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$work" "$work/ipc.jar" "$work"/app/cambuzz/campus/*.class
(cd "$work" && zip -q plain.apk classes.dex)
"$TOOLS/zipalign" -f 4 "$work/plain.apk" "$work/aligned.apk"
"$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STORE_PASS --ks-key-alias cambuzz --out build/CamBuzz.apk "$work/aligned.apk"
"$TOOLS/zipalign" -c 4 build/CamBuzz.apk
"$TOOLS/apksigner" verify --verbose --print-certs build/CamBuzz.apk
"$TOOLS/aapt" dump badging build/CamBuzz.apk | sed -n "1,12p"
