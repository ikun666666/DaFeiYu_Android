set -eu
mkdir -p build
r=build/rhino-1.7.15.1.jar
if [ ! -f "$r" ]; then
 curl -fsSL --retry 2 https://repo.maven.apache.org/maven2/org/mozilla/rhino/1.7.15.1/rhino-1.7.15.1.jar -o "$r.tmp"
 mv "$r.tmp" "$r"
fi
echo "f3520a0e2e22d550f1216a456be233eb5385bf08e3219407dece7a16369eb38f  $r" | sha256sum -c -
