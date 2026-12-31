set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
jar=build/json-20240303.jar
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$jar" -d "$out" Ptc.java Knobs.java ScreenTask.java Mcp.java Sight.java Apps.java Office.java WorkOrder.java Intentions.java MoveIntent.java Report.java IslandTime.java Catalog.java Berth.java Turn.java Plan.java Cues.java Deep.java Output.java MediaApi.java Anchor.java KeyInput.java Recall.java ContextSegment.java Transition.java test/VisionCheck.java
java -cp "$out:$jar" studio.rice.whale.VisionCheck
