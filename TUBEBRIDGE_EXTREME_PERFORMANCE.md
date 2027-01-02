# TubeBridge 3.0.0 — Extreme Performance Edition
Hamato Yoshi · versionCode 29 · app.tubebridge.tv · Android TV ARM32/ARM64

## Scope and limitations
Cumulative source overlay of the supplied 2.0.1 archive (which includes 1.0.6, 1.0.7, 2.0.0). GitHub main checked at 726391d4034fb2e88978fc6a81d64a34f89e76e4 (1.0.5). Apply to that exact clean TV-only baseline or exact preceding overlay, not upstream SmartTube or a diverged branch. No layout/resource/icon/manifest/splash/signing/workflow/updater modifications in this overlay relative to 2.0.1. No new UI, no changes to decoder or buffer thresholds relative to 2.0.1. Prior optimizations are cumulative, not all individually revalidated on device.

New production changes relative to 2.0.1:
- TubeRuntimePolicy.videoId: two 64-bit ASCII membership masks, with explicit range guards. Same accepted characters/length. 720,929 exhaustive position/UTF-16 and length/null checks. Microbenchmark gain confirmed on x86_64 JVM, not on ARM ART.
- GlideCachingModule: one conservative memory classification reused for disk and RAM cache configuration. Previously one to two constrained() queries (plus separate low-RAM query). Now one classification, same cache thresholds, no persistent cache clearing; changes in available memory during initialization can naturally affect old vs new decision. No measured image/startup latency gain yet.
- TubeAdaptiveLoadControl: return before heap inspection for permanently ineligible instances; retains pressure and network checks when eligible. This removes unnecessary heap probes, not a measured network throughput increase. No network protocol rewrite.
- Existing R8 and ProfileInstaller opt-in flags retained; no compiler changes enabled by default. Candidate Baseline Profile retained, not an on-device generated profile. See TUBEBRIDGE_PERFORMANCE_LAB.md; use a local test checkout. Do not publish experimental artifacts before verifying their behavior and signatures.
- New standalone benchmark and TV results comparator. No Kotlin/Rust/C++ library added to production APK. No new dependencies in default build.

## Measured language comparison
See tools/tubebridge-lab/extreme/BENCHMARK-RUN-{1,2,3}.txt. Java 21, Kotlin 1.9, g++ 14.2, x86_64. Three independent invocations; each workload 9 timed rotated runs per implementation after warm-up. Same deterministic 4096-ID fixture (3072 valid, 1024 invalid). Task A checks Java Strings individually; C++ uses one JNI call and UTF-16 copy per ID. Task B checks already packed ASCII bytes with a JNI call per 4096 IDs (packing cost excluded). These are two access patterns for ID validation, not JSON parsing, networking, decoding or real catalog performance. First two invocations compared candidate mask against unchanged production range code. Third measured actual new production mask against explicit range reference. Third results (ns/ID, medians): A Java range 40.42, Kotlin 28.31, C++ 51.56, Java mask 11.32. B Java range 28.89, Kotlin 28.94, C++ 7.34, Java mask 9.30. Java mask A is ~3.57x faster in this run; ratios varied between runs. C++ batch not integrated: packing cost, memory, ABI and ART effects unmeasured. Rust source and optional JNI build provided, not executed: no rustc, no network access to obtain it. No fabricated fourth result.

Run on Linux with JDK, kotlinc, g++; optional rustc for fourth implementation (not yet compiler-validated):
```
bash tools/tubebridge-lab/extreme/run.sh
bash tools/tubebridge-lab/extreme/run_policy_tests.sh
```
807,833 Java assertions across five test programs plus 13 synthetic Python tests passed in this session. Java parser checked 30 files; no Android type checking or APK build. Historical result logs from previous editions remain historical. Benchmark samples measure only small workloads, not actual improvement in playback.

## Build / measure / release
Use clean repository (PowerShell):
```
cd "$HOME\TubeBridge-Final"
git pull --ff-only origin main
git status
# Ensure clean TV-only main, expected commit or known exact predecessor.
Expand-Archive -Path "F:\Opera\TubeBridge-3.0.0-Extreme-Performance.zip" -DestinationPath "$HOME\TubeBridge-Final" -Force
git diff --stat
git diff -- smarttubetv/build.gradle
git add .
git commit -m "TubeBridge 3.0.0 Extreme Performance"
git push origin main
```
Before installation collect old version startup/PSS with TV awake and same conditions (Python 3 and ADB):
```
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out before-300
```
Manual APK Builder on main: check build success, APK package/version/ABI and permanent signing cert matching installed version before installing. If signer differs, stop; do not uninstall or create new key. Do not tag untested code. After installing the matching APK using adb install -r, check login, menus, images, playback 1080p/60 and 4K if supported, seek, live, Connect, settings, 3-sec greeting and update path. Then:
```
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out after-300
python tools/tubebridge-lab/extreme/compare_tv.py before-300/result.json after-300/result.json
```
Compare ten or more same videos separately using existing phase logs; no catalog-ready or playback times inferred from Activity TotalTime. See previous lab README for R8 and Baseline Profile A/B setup (ordinary build, R8 only, profile only, combined); keep same signing and record compilation state. If full device regressions pass, publish `git tag v3.0.0` then `git push origin v3.0.0` once. Existing builder publishes only on tags and validates permanent signing. No repository mutation, Gradle build or signed APK performed here; SDK, ADB, Rust and signing secrets unavailable.
