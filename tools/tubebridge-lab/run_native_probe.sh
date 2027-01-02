#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
jdk=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
g++ -O3 -std=c++11 -shared -fPIC -I"$jdk/include" -I"$jdk/include/linux" tools/tubebridge-lab/native_probe.cpp -o "$work/libtubeprobe.so"
javac --release 8 -d "$work" common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils/TubeRuntimePolicy.java tools/tubebridge-lab/NativeProbe.java
java -Djava.library.path="$work" -cp "$work" NativeProbe
