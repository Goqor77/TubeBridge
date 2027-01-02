#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
u=common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils
khome=$(cd "$(dirname "$(readlink -f "$(command -v kotlinc)")")/.." && pwd)
coroutines=${COROUTINES_JAR:-$khome/lib/kotlinx-coroutines-core-jvm.jar}
test -f "$coroutines"
kotlinc "$u/TubeRequestEpoch.kt" "$u/TubeStartupTasks.kt" tools/tubebridge-lab/ultimate/UltimateTest.kt -cp "$coroutines" -jvm-target 1.8 -include-runtime -d "$work/ultimate.jar"
javac --release 8 -cp "$work/ultimate.jar:$coroutines" -d "$work" tools/tubebridge-lab/ultimate/JavaAbiTest.java
java -cp "$work/ultimate.jar:$coroutines" UltimateTestKt
java -cp "$work:$work/ultimate.jar:$coroutines" JavaAbiTest
