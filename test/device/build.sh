#!/bin/bash
set -eu
cd "$(dirname "$0")/../.."
source tools/android-env.sh
out=build/device
mkdir -p "$out"
rm -f "$out/test.apk"
sdk=build/sdk36.jar
aapt2 link -I "$sdk" --manifest test/device/AndroidManifest.xml -o "$out/test.apk"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$sdk:$FISH_ANDROID_TOOLS/core-lambda-stubs.jar" -cp "build/classes:$sdk" -d "$out" test/device/*.java
d8 --min-api 26 --lib "$sdk" --classpath build/classes --output "$out" "$out"/studio/rice/whale/*.class
if [ -n "${SMOKE_JS:-}" ]; then
 mkdir -p "$out/assets"
 cp "$SMOKE_JS" "$out/assets/sample.js"
 (cd "$out" && zip -q test.apk assets/sample.js)
fi
cd "$out"
zip -q test.apk classes.dex
zipalign -f 4 test.apk aligned.apk
apksigner sign --ks "$FISH_KEYSTORE" --ks-pass env:FISH_STORE_PASS --out smoke.apk aligned.apk
apksigner verify smoke.apk
