set -eu
mkdir -p build/voice
cd build/voice
fetch(){
 if ! test -f "$1"; then curl -fsSL --retry 2 "$2" -o "$1.tmp"; mv "$1.tmp" "$1"; fi
 echo "$3  $1" | sha256sum -c -
}
base=https://github.com/k2-fsa/sherpa-onnx/releases/download
fetch sherpa.aar "$base/v1.12.14/sherpa-onnx-static-link-onnxruntime-1.12.14.aar" 05532ae681f14f13e22642db950b96ba20326db0d3da4fabf0b058ad6cd41f66
fetch kotlin20.jar https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.0.21/kotlin-stdlib-2.0.21.jar f31cc53f105a7e48c093683bbd5437561d1233920513774b470805641bedbc09
fetch speaker.onnx "$base/speaker-recongition-models/3dspeaker_speech_campplus_sv_zh-cn_16k-common.onnx" e6af4d4c444f3dab01d991bb9b7d5af98eb979e329f6c8880a19d5553561ed25
dir=sherpa-onnx-kws-zipformer-wenetspeech-3.3M-2024-01-01
fetch kws.tar.bz2 "$base/kws-models/$dir.tar.bz2" b2f7c89690dc8ce4c6ed6afeab7cd800c36ad1421fb6b6302b4a4b194cf7f35f
test -d "$dir" || tar xjf kws.tar.bz2
unzip -p sherpa.aar classes.jar > sherpa.jar
mkdir -p lib/arm64-v8a assets/kws
for abi in arm64-v8a armeabi-v7a x86_64 x86; do
 mkdir -p "lib/$abi"
 unzip -joq sherpa.aar "jni/$abi/*.so" -d "lib/$abi"
done
for i in encoder decoder joiner;do cp "$dir/$i"-epoch-12-*.int8.onnx assets/kws/$i.onnx;done
cp "$dir"/tokens.txt speaker.onnx assets/kws/
echo 'b ā b ā b ā b ā b ā b ā b ā b ā @reserved' > assets/kws/base.txt
