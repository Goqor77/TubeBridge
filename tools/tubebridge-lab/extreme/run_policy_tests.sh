#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
work=$(mktemp -d);trap 'rm -rf "$work"' EXIT
u=common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils
kotlinc "$u/TubeKotlinPolicy.kt" -jvm-target 1.8 -include-runtime -d "$work/kotlin.jar"
javac --release 8 -cp "$work/kotlin.jar" -d "$work" "$u"/{TubeRuntimePolicy,TubeCachePolicy,TubeFastStartPolicy,TubeSpeedStats,TubeTurboPolicy,TubePlaybackPolicy}.java tools/tubebridge-tests/{ExtremePolicyTest,NativeEnginePolicyTest,SpeedPolicyTest,TurboPolicyTest}.java tools/tubebridge-lab/MedianTest.java
for t in ExtremePolicyTest NativeEnginePolicyTest SpeedPolicyTest TurboPolicyTest MedianTest;do java -cp "$work:$work/kotlin.jar" "$t";done
(cd tools/tubebridge-lab && python3 -m unittest -v test_tv_benchmark.py)
(cd tools/tubebridge-lab/extreme && python3 -m unittest -v test_compare_tv.py)
