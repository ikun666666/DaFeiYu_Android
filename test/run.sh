set -eu
cd "$(dirname "$0")/.."
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
jar=${JSON_JAR:-build/json-20240303.jar}
if ! test -f "$jar" && test -z "${JSON_JAR:-}"; then
 mkdir -p build
 curl -fsSL --retry 2 'https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar' -o "$dir/json.jar"
 echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $dir/json.jar" | sha256sum -c -
 mv "$dir/json.jar" "$jar"
fi
bash tools/engine.sh
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$jar:build/rhino-1.7.15.1.jar" -d "$dir" Ptc.java Knobs.java ScreenTask.java Mcp.java Sight.java Apps.java Office.java WorkOrder.java Pastime.java JavaScript.java Life.java Intentions.java Preview.java MoveIntent.java Report.java IslandTime.java Catalog.java Berth.java Turn.java Plan.java Cues.java Deep.java Output.java MediaApi.java Anchor.java KeyInput.java Recall.java ContextSegment.java Transition.java test/*Test.java
for t in TransitionTest DeepTest AgentTest KeyInputTest AnchorTest MediaTest CompanionTest BerthTest CatalogTest ReportTest MoveTest PlanTest ActionTest LifeTest CacheTest ToolsTest ProtocolTest PtcTest;do java -ea -cp "$dir:$jar:build/rhino-1.7.15.1.jar" studio.rice.whale.$t; done
