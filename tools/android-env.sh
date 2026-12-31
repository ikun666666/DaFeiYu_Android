# Source from the repository root. Allow a regular SDK install as well as
# a standalone unpacked copy of Android Build Tools.
sdkroot="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -z "${FISH_ANDROID_TOOLS:-}" ]]; then
 if [[ -n "$sdkroot" && -d "$sdkroot/build-tools" ]]; then
  FISH_ANDROID_TOOLS=$(find "$sdkroot/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)
 elif [[ -f "$PWD/../android-15/core-lambda-stubs.jar" ]]; then
  FISH_ANDROID_TOOLS="$PWD/../android-15"
 elif command -v aapt2 >/dev/null; then
  FISH_ANDROID_TOOLS=$(dirname "$(readlink -f "$(command -v aapt2)")")
 fi
fi
if [[ ! -f "${FISH_ANDROID_TOOLS:-}/core-lambda-stubs.jar" ]]; then
 echo '请指定 FISH_ANDROID_TOOLS 所在目录，需要 Android SDK Build Tools 35 或更新版。' >&2
 exit 1
fi
FISH_ANDROID_TOOLS=$(cd "$FISH_ANDROID_TOOLS" && pwd)
export PATH="$FISH_ANDROID_TOOLS:$PATH"
export FISH_STORE_PASS="${FISH_STORE_PASS:-android}"
if [[ -z "${FISH_KEYSTORE:-}" ]];then
 FISH_KEYSTORE="$HOME/.android/dafeiyu-debug.jks"
 if [[ ! -f "$FISH_KEYSTORE" ]]; then
  (umask 077; mkdir -p "$(dirname "$FISH_KEYSTORE")"
   keytool -genkeypair -keystore "$FISH_KEYSTORE" -alias dafeiyu-debug -storepass:env FISH_STORE_PASS \
     -keypass:env FISH_STORE_PASS -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US')
 fi
fi
if [[ ! -f "$FISH_KEYSTORE" ]]; then echo '找不到指定的本地签名文件。' >&2; exit 1; fi
FISH_KEYSTORE=$(realpath "$FISH_KEYSTORE")
