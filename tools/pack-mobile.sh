set -eu
source tools/android-env.sh
dist="${FISH_DIST:-$PWD/build/dist}"
mkdir -p "$dist"
dist=$(realpath "$dist")
cd build
cp base.apk mobile.apk
zip -qd mobile.apk 'lib/armeabi-v7a/*' 'lib/x86/*' 'lib/x86_64/*'
zipalign -f 4 mobile.apk mobile-aligned.apk
apksigner sign --ks "$FISH_KEYSTORE" --ks-pass env:FISH_STORE_PASS --out Rice-arm64.apk mobile-aligned.apk
apksigner verify Rice-arm64.apk
cp Rice-arm64.apk "$dist/DaFeiYu-0.19-arm64.apk"
cp Rice.apk "$dist/DaFeiYu-0.19.apk"
cd "$dist"
zip -q -0 DaFeiYu-0.19-arm64.zip DaFeiYu-0.19-arm64.apk
