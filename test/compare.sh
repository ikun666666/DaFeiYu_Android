#!/bin/bash
# Paid comparison, intentionally separate from test/run.sh.
set -eu
cd "$(dirname "$0")/.."
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
jar=build/json-20240303.jar
bash tools/engine.sh
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$jar:build/rhino-1.7.15.1.jar" -d "$dir" Ptc.java Knobs.java ScreenTask.java Mcp.java Sight.java Apps.java Office.java WorkOrder.java Pastime.java JavaScript.java Intentions.java MoveIntent.java Report.java IslandTime.java Catalog.java Berth.java Turn.java Plan.java Cues.java Deep.java Output.java MediaApi.java Anchor.java KeyInput.java Recall.java Transition.java test/live/Compare.java
java -cp "$dir:$jar:build/rhino-1.7.15.1.jar" studio.rice.whale.Compare
