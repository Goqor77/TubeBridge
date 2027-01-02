# TubeBridge 2.0.1 — Native Performance Lab (Hamato Yoshi)

Cumulative overlay of the exact 2.0.0 archive, itself based on GitHub main 1.0.5 commit 726391d4034fb2e88978fc6a81d64a34f89e76e4. VersionCode 28. Apply only to that baseline or the exact intervening overlays. If main has diverged, review and merge instead of overwriting files. No resources, UI, splash, manifest, signature configuration, updater or build workflow changed. No C++ or Kotlin added to application. Default release compiler behavior remains unchanged.

New runtime change: reuse a synchronized 10-element scratch array for the rolling median of ready timings, avoiding repeated allocation, preserving results. 20,000 randomized sequence checks passed. Not a measured application speedup.

## Build and test the normal variant first

Use a clean repository and extract this archive at its root, review `git diff` and commit. Push main only when ready. The existing GitHub workflow can compile a manual test build using persistent secrets; inspect its signing result before installing with `adb install -r` (choose matching ABI). Do not uninstall, recreate a key or downgrade the installed app. Do not publish a tag until device tests pass. No Android build was performed in this environment. GitHub was not modified.

## TV measurements on Windows (Python 3 and platform-tools required)

With TV awake, no other active playback, and the same network/account/quality, save old version data BEFORE installing a newer APK. This test force-stops and relaunches TubeBridge 10 times; it does not clear data, install or change settings. Close other apps manually. Repeat using identical device and cache conditions. `TotalTime` measures activity startup, not catalog-ready time or the three-second greeting. PSS is sampled after the same settling interval; compare separately from startup.

```
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out before-201
# After installing the signed new APK:
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out after-201
```

Play the same ten or more videos and collect phase logs using TUBEBRIDGE_NATIVE_ENGINE.md. Compare using `tools/tubebridge-tests/compare_playback.py`. Also check errors, stutters, first frame, live, seek, return focus, account switching, Connect and updates. Do not add medians of independent phases or compare differently warmed caches. The ADB parser passed eight synthetic tests; live ADB is unavailable here.

## Experimental compiler configurations (separate local test branch, not release tags)

Project uses AGP 7.4.2. Ordinary builds leave both properties false. R8 experimental flag uses existing ProGuard rules (including dontobfuscate); resource shrinking stays off. Rules may need additional reflection/JNI/serialization keep rules. Test with existing local keystore.properties (do not commit credentials). Do not publish experimental artifacts. `-PtubeR8=true` affects release build types; use only requested stfdroid task. Gradle wrapper and SDK required. Keep variants' output copies separate, because names are identical. First compare normal vs R8, then profile alone, then both. Use a spare TV or install same version signed by same key for A/B; never uninstall just to change signing.

```
.\gradlew.bat :smarttubetv:assembleStfdroidRelease -PtubeR8=true
```

Baseline candidate rules are manually selected from inspected startup and player methods, NOT a device-generated trace. Only on a separate test checkout with no existing profile: copy `tools/tubebridge-lab/baseline-candidate.txt` to `smarttubetv/src/main/baseline-prof.txt`, then build:

```
.\gradlew.bat :smarttubetv:assembleStfdroidRelease -PtubeProfile=true
```

Opt-in adds ProfileInstaller 1.3.1 for stfdroid. Check compatibility of resolved AndroidX dependencies and APK `assets/dexopt/baseline.prof` and `.profm`. This is uncompiled candidate configuration, not proven. Android 11 sideloaded builds need profile installation/ART compilation verification; allow app startup and profile installation, then on test device check `adb shell dumpsys package dexopt` and if supported use `adb shell cmd package compile -m speed-profile -f app.tubebridge.tv` for the profile variant. Do not compare a compiled profile build against an uncompiled baseline without documenting compilation states. Remove candidate profile from test checkout when finished. See Android docs: https://developer.android.com/topic/performance/baselineprofiles/overview and https://developer.android.com/topic/performance/baselineprofiles/debug-baseline-profiles . Enable for production only after build, signature and on-device regression testing; no AGP upgrade in this patch.

## C++ experiment

`bash tools/tubebridge-lab/run_native_probe.sh` on Linux with JDK/g++. Compiles JNI C++ and Java, checks 65,539 cases and measures 7 alternating runs after warmup on desktop x86_64 JVM. Results in NATIVE-PROBE-RESULTS.txt. This is the existing 11-character video-ID validation only, not decoding, network or Android ART. Native call slower in this test; keep Java. No native library packaged into app. ARM device measurements needed before considering other native code.

Prior result files are historical, not re-run in this update. No actual TV performance percentage claimed.
