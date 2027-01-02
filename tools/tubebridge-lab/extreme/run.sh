#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
lab=tools/tubebridge-lab/extreme
jdk=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
java -version 2>&1; kotlinc -version 2>&1; g++ --version | head -n1; uname -m
kotlinc "$lab/KotlinProbe.kt" -jvm-target 1.8 -include-runtime -d "$work/kotlin.jar"
args=(); rust=(); link=()
if command -v rustc >/dev/null; then
  rustc --version; rustc --edition 2021 --crate-type staticlib -C opt-level=3 -C panic=abort "$lab/extreme.rs" -o "$work/librustprobe.a"
  args=(-DWITH_RUST); link=("$work/librustprobe.a" -ldl -lpthread -lm); rust=(rust)
fi
g++ -O3 -std=c++11 -shared -fPIC -I"$jdk/include" -I"$jdk/include/linux" "${args[@]}" "$lab/extreme.cpp" "${link[@]}" -o "$work/libextreme.so"
javac --release 8 -cp "$work/kotlin.jar" -d "$work" common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils/TubeRuntimePolicy.java "$lab/ExtremeBench.java"
java -Djava.library.path="$work" -cp "$work:$work/kotlin.jar" ExtremeBench "${rust[@]}"
