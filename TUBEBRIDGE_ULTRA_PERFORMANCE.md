# TubeBridge 3.1.0 Ultra Performance — Hamato Yoshi

Cumulative source overlay, versionCode 30. Base: GitHub TV-only main 1.0.5 (726391d4034fb2e88978fc6a81d64a34f89e76e4) plus the exact 3.0.0 Extreme Performance archive. Do not overwrite a diverged checkout. No resource, layout, theme, splash, icon, manifest, signature, updater or workflow change relative to 3.0.0. No production Kotlin/Rust/C++ additions. No change to image formats, pixel dimensions, animation policies, video quality selection or buffer thresholds in this update. Existing earlier edition behaviors are retained; no new assertion of perfect visual parity without device checks.

## Changes and scope
- Next-video preload: gate on playing and remaining duration before network/ActivityManager calls. Existing 8–45 s remaining window and >=60 s duration; recheck after system queries. No new metadata requests or video-segment downloads. Existing feature opt-in, privacy/account/lite/live gates remain. `TubeNextPolicy` base file was verified against main's Git blob, then its predicate factored. In a synthetic 30-min scenario (1 tick/s, no successful preload, all other guards pass), possible expensive guard invocations 1800 -> 38 (97.89% fewer); this is not actual ADB timing or traffic. Real tick cadence and successful preloads change these numbers.
- Focus warm-up: short-circuit RAM service check when the network or measured throughput makes warming ineligible. Existing 10 Mbps threshold and all privacy gates unchanged.
- MemoryGuard: if recent OS memory pressure already forbids extra work, do not query heap statistics. Same decision criteria.
- Adaptive LoadControl: for permanently ineligible instances, use original superclass buffer logic without periodic network sampling. Existing constructor prioritizes time over bytes, so same fallback targets. No change to decoder, media renderer or player UI. Android integration must still be compiled/tested.
- New offline frame statistics tool for `dumpsys gfxinfo ... framestats`. Eight synthetic tests. UI frame completion time is NOT video decoder FPS, actual display latency or official Android jank classification.
- R8 and Baseline Profiles flags preserved. New optional `-PtubeShrink=true` requires `-PtubeR8=true`. Defaults false. No AGP upgrade. Resource removal and R8 can affect reflection, dynamic resources, sign-in, themes and features: do not publish experimental builds until full regression and A/B tests pass. Startup Profiles, GPU/decoder rewrites, thermal control, video-segment preload, leak detection and a new network stack are not implemented; need on-device profiling first. No claim of full maximum speed or measured app-wide improvement.

## Tests run in this session
`tools/tubebridge-lab/ultra/TEST-RESULTS.txt`: 807,833 earlier Java assertions re-run; 52,330 new assertions (old vs new preload predicate, randomized + boundary cases, focus warm gate, synthetic counts). Total 860,163 assertions. 21 Python tests (13 existing + 8 new). Java syntax-only compiler parse of 32 files. The tests use exact base `TubePerformancePolicy.java` (Git blob 21fda2383342051a514cf46246c5bbb3a4303851) which already exists in the full repository. These are not a Gradle build, Android runtime or actual benchmark on the TV. Earlier benchmark reports in the archive are historical. Run from full repo: `bash tools/tubebridge-lab/ultra/run.sh` and `bash tools/tubebridge-lab/extreme/run_policy_tests.sh`.

## Installation and measurement (Windows PowerShell)
1. Back up current checkout / commit changes; don't overwrite dirty tree. `cd "$HOME\TubeBridge-Final"`; `git pull --ff-only origin main`; `git status`. Extract this ZIP at repository root only on exact baseline or known exact intervening overlays. Inspect diff. Do not commit keystore.properties or signing secrets. Commit and push to main. Use GitHub APK Builder manual workflow, not a release tag. Confirm package `app.tubebridge.tv`, 3.1.0, code 30 and ARM32 (armeabi-v7a) on Yandex TV. Verify persistent signer matches installed APK before `adb install -r`. No uninstall / new key / release until tested. GitHub has not been modified; Android SDK, ADB, signing key unavailable here, no APK compiled.
2. Before installing newer build, on same awake TV/network/account/cache state:
```
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out before-310
```
3. After install and checking functionality:
```
python tools/tubebridge-lab/tv_benchmark.py --serial 192.168.15.60:5555 --out after-310
python tools/tubebridge-lab/extreme/compare_tv.py before-310/result.json after-310/result.json
```
4. UI frames: use same display refresh rate, identical remote-control route and cache conditions, reset gfx counters immediately before the route (only diagnostic counters; no user data deletion). Example for confirmed 60 Hz; substitute actual refresh rate. Repeat before and after, use different file names.
```
adb -s 192.168.15.60:5555 shell dumpsys gfxinfo app.tubebridge.tv reset
# Perform same navigation sequence; capture promptly (limited recent ring buffer).
adb -s 192.168.15.60:5555 shell dumpsys gfxinfo app.tubebridge.tv framestats > frames-before.txt
python tools/tubebridge-lab/ultra/frame_stats.py frames-before.txt --hz 60
```
5. Check same video set and quality, first frame/format logs, rebuffer events; use existing compare_playback.py; check live, seek, login, Connect, all themes and 3-second splash. Save before/after screenshots of same screen on same TV/account for visual parity. Record failed launches too, not just successful ones. Optional diagnostic `adb shell dumpsys thermalservice` and `adb shell dumpsys meminfo app.tubebridge.tv` if device supports them; record temperature state and memory over a long playback/navigation session. Do not claim leak absence from a single PSS capture.
6. Compiler A/B in a separate test checkout: ordinary build vs `-PtubeR8=true`, vs profile-only (see TUBEBRIDGE_PERFORMANCE_LAB.md), then combined, then resource shrink experiment `-PtubeR8=true -PtubeShrink=true`. Local Gradle SDK and matching key required. Don't upload experimental builds as public releases. Maintain comparable ART compilation and profile state. Preserve full resource quality. If any regression, keep defaults.
7. Only after successful full build/device validation: `git tag v3.1.0` and `git push origin v3.1.0` once. Existing tag workflow publishes signed APKs. Existing auto-updater checks same signer and increased code. Do not change keys.
