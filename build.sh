set -eu
cd "$(dirname "$0")"
mkdir -p build
source tools/android-env.sh
sdk="$PWD/build/sdk36.jar"
if ! test -s "$sdk"; then
 curl -fsSL --retry 2 https://dl.google.com/android/repository/platform-36_r02.zip -o build/platform.zip
 echo '37607369a28c5b640b3a7998868d45898ebcb777565a0e85f9acf36f29631d2e  build/platform.zip' | sha256sum -c -
 unzip -p build/platform.zip '*/android.jar' > "$sdk.tmp"
 mv "$sdk.tmp" "$sdk"
fi
rm -rf build/classes/studio/rice/whale
cd "$(dirname "$0")"
mkdir -p build/classes
bash tools/voice.sh
bash tools/engine.sh
aapt2 compile --dir res -o build/res.zip
aapt2 link -A assets -I "$sdk" --manifest AndroidManifest.xml --java build -o build/base.apk build/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$sdk:$FISH_ANDROID_TOOLS/core-lambda-stubs.jar" -cp "$sdk:build/voice/kotlin20.jar:build/voice/sherpa.jar:build/rhino-1.7.15.1.jar" -d build/classes *.java build/studio/rice/whale/R.java
d8 --min-api 26 --lib "$sdk" --output build build/voice/kotlin20.jar build/voice/sherpa.jar build/rhino-1.7.15.1.jar build/classes/studio/rice/whale/*.class
cd build
zip -q base.apk classes.dex
mkdir -p js/assets/rhino
(cd js && unzip -oq ../rhino-1.7.15.1.jar 'org/mozilla/javascript/resources/*.properties' && unzip -joq ../rhino-1.7.15.1.jar META-INF/LICENSE.txt META-INF/NOTICE.txt -d assets/rhino && zip -qr ../base.apk org assets)
(cd voice && zip -qr ../base.apk lib assets)
zipalign -f 4 base.apk aligned.apk
apksigner sign --ks "$FISH_KEYSTORE" --ks-pass env:FISH_STORE_PASS --out Rice.apk aligned.apk
apksigner verify --verbose Rice.apk
aapt dump badging Rice.apk | head -18
