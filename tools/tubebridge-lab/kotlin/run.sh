#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
u=common/src/main/java/com/liskovsoft/smartyoutubetv2/common/utils
kotlinc "$u/TubeKotlinPolicy.kt" "$u/TubeSearchSession.kt" tools/tubebridge-lab/kotlin/CacheCandidate.kt -jvm-target 1.8 -include-runtime -d "$work/kotlin.jar"
javac --release 8 -cp "$work/kotlin.jar" -d "$work" "$u/TubeCachePolicy.java" "$u/TubeFastStartPolicy.java" tools/tubebridge-lab/kotlin/KotlinMigrationTest.java
java -cp "$work:$work/kotlin.jar" KotlinMigrationTest
