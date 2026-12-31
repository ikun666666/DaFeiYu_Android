#!/bin/bash
# Android 16 framework simulation on JDK 21. Run bash build.sh once for the SDK,
# generated R.java and speech dependencies. No device, model key or networked AI.
set -eu
cd "$(dirname "$0")/../.."
if ! test -f build/studio/rice/whale/R.java; then
  echo 'Run bash build.sh to prepare the app resources.' >&2
  exit 1
fi
cache=${SIM_CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/dafeiyu-robolectric}
mkdir -p "$cache"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
# Runtime dependency closure of JUnit 4.13.2, Robolectric 4.16.1 and its API 36 image.
deps=
while read -r hash path; do
  jar=$cache/${path##*/}
  if ! echo "$hash  $jar" | sha256sum --check --status; then
    case $path in
      androidx/*) repo=https://dl.google.com/dl/android/maven2 ;;
      *) repo=https://repo.maven.apache.org/maven2 ;;
    esac
    curl -fsSL --retry 2 "$repo/$path" -o "$out/download"
    echo "$hash  $out/download" | sha256sum --check --status
    mv "$out/download" "$jar"
  fi
  case $path in
    *.aar) unzip -p "$jar" classes.jar > "$out/${jar##*/}.jar"; jar=$out/${jar##*/}.jar ;;
    */android-all-instrumented/*) platform=$jar; continue ;;
  esac
  deps="$deps:$jar"
done < test/simulation/dependencies.sha256

bash tools/engine.sh
app=build/rhino-1.7.15.1.jar:build/voice/sherpa.jar:build/voice/kotlin20.jar
files=(*.java test/simulation/AndroidTest.java)
suite=AndroidTest
# Optional paid test with in-memory credentials and synthetic input only.
if [[ ${1:-} == --work || ${1:-} == --replay || ${1:-} == --live || ${1:-} == --long || ${1:-} == --memory || ${1:-} == --archive || ${1:-} == --cache ]]; then
  suite=LiveTest
  if [[ $1 != --live ]]; then suite=LongTest; fi
  if [[ $1 == --work ]]; then suite=WorkTest; fi
  if [[ $1 == --replay ]]; then suite=ProjectionTest; fi
  if [[ $1 == --memory || $1 == --archive || $1 == --cache ]]; then export FISH_MEMORY="$1"; fi
  files=(test/live/*.java)
  for file in *.java; do [[ $file == Vault.java ]] || files+=("$file"); done
fi
java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -cp "build/sdk36.jar:$app$deps" \
  -d "$out" "${files[@]}" build/studio/rice/whale/R.java
java -Drobolectric.dependency.dir="$cache" -cp "$out:$platform:$app$deps" \
  org.junit.runner.JUnitCore studio.rice.whale."$suite"
