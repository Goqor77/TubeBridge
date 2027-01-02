#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
u=common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils
javac --release 8 -d "$work" "$u"/{TubeNextPolicy,TubePerformancePolicy,TubeTurboPolicy}.java tools/tubebridge-tests/UltraPolicyTest.java
java -cp "$work" UltraPolicyTest
(cd tools/tubebridge-lab/ultra && python3 -m unittest -v test_frame_stats.py)
