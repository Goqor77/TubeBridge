# TubeBridge 2.0.0 Native Engine — Hamato Yoshi

Cumulative source overlay: existing Turbo 1.0.7 archive (includes 1.0.6), based on verified GitHub main commit `726391d4034fb2e88978fc6a81d64a34f89e76e4` (1.0.5). Also compatible with the exact preceding Speed/Turbo overlays. VersionCode 27. Package ID unchanged. No resource XML, theme, icon, splash timing, settings layout, signing secrets, signing configuration, update workflow, manifest or dependencies added or modified by this edition. Android TV only. No new native libraries.

## New changes versus 1.0.7

- Reuse caller's fresh ActivityManager.MemoryInfo when choosing playback profile; eliminates a duplicate getMemoryInfo call in the adaptive load-control initialization path and repeated policy calculation. Immediate heap/OS trim pressure check retained. Adaptive buffer network sampling now disables its reduced-buffer path under recent trim/low heap pressure (sample interval remains at most 2 s when called). Does not kill apps, change chosen resolution, or bypass explicit buffer choices.
- Reject invalid bandwidth callbacks before querying ConnectivityManager; same thresholds and accepted samples as before. Avoid compiling a regex and allocating matcher for video-ID validation; 11-character ASCII validation is equivalent to previous pattern.
- Avoid scheduling focus metadata prefetch when outside Home, Lite Mode is active or existing opt-in is disabled. Full existing guards still run at execution time. No new speculative downloads.
- Disk image cache: preserve existing caps under 4 GiB free; 64 MiB at >=4 GiB; at >=8 GiB, 96 MiB on constrained devices and 128 MiB otherwise. No increase to bitmap RAM or changes to image dimensions. Free space is checked when Glide initializes, not a continuous disk quota guarantee.
- Retain all previous Speed/Turbo mechanisms and diagnostics. No Kotlin/C++ rewrite: no profiling evidence yet justifies it. R8 and Baseline Profiles are not enabled by this patch; existing release has minification disabled, so reflection/serialization/auth and ABI regression tests would be required before changing compiler settings.

## Tests

See NATIVE-TEST-RESULTS.txt for actual JDK 21 --release 8 policy tests and Java syntax parsing. 65,704 new Java assertions, including 65,536 character equivalence cases; 1,523 previous assertions (one cache expectation updated deliberately). Parser tested with synthetic logs only. Android compilation and TV profiling were not performed; no actual playback speedup or memory saving percentage is asserted. No signed APK was produced. Previous TURBO-TEST-RESULTS.txt is historical.

## Build

On clean main at 1.0.5 or exact local 1.0.6/1.0.7, extract ZIP in repo root, inspect git diff, commit and push. If branch has diverged, merge/review before applying. Use existing APK Builder workflow_dispatch on main, test on both TV ABIs, then tag v2.0.0 only after testing. Never recreate existing signing key or delete old app; ensure build reports persistent signing and certificate matches installed app. GitHub was not modified by preparation of this archive.

## Measuring

On the same TV, account, network, video list and manually selected quality, play at least ten videos (same ordering and comparable cache state) per version. Restart app before each batch to isolate process logs; do not compare cold run with warm run. On Windows PowerShell, for each batch while TubeBridge remains running:

```
$tvPid = (adb shell pidof app.tubebridge.tv).Trim()
adb logcat -d --pid=$tvPid -v brief -s TubeFastStart:D TubeSpeed:D TubeTurbo:D | Out-File -Encoding utf8 before.txt
adb shell dumpsys meminfo app.tubebridge.tv > before-memory.txt
```

Repeat for after.txt and after-memory.txt. If multiple ADB devices are connected, choose device via adb -s or ANDROID_SERIAL. If pidof yields multiple PIDs, select the main process explicitly. If old TV logcat lacks --pid, capture live with tag filter in a fresh terminal before starting each batch. Old logs may not contain first-frame timings; report unavailable rather than estimate. Compare with `python tools/tubebridge-tests/compare_playback.py before.txt after.txt`. Logs are not click-to-first-frame timings; phases cannot be added. Check failed opens, rebuffering, playback quality, pause/seek, UI focus, account switching, updates, and live playback separately. No need to expose account details or signing credentials.
