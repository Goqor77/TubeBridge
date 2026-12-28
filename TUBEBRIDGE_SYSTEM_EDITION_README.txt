TubeBridge — System Edition cumulative patch (1.0.0)
Developer: Hamato Yoshi
Apply over existing complete TubeBridge project. Not a standalone project or APK.
Settings > Player > TubeBridge system tools (Russian: Системные функции TubeBridge).
Device Profiles: Auto, Lite, Balanced, Performance. Normal adaptive buffer only; 15/30/45 s target, existing RAM caps; pressure or safe mode overrides performance. No measured gain.
Crash Guard: two recorded unhandled exceptions within 120 s activate safe mode for 30 min. Disables optional codec fallback/preload/quality fallback/DRC/voice/silence/update check, warmup and local web remote; preserves existing UI, stored preferences and existing crash handler. No forced restart, no detection of OS kill/ANR or failures before handler setup.
Diagnostics: on-demand PSS, storage, profile, crash counts, OS network validation/metering, app UID receive rate and process CPU relative to one core since prior snapshot. First rate sample unavailable; not actual Internet speed or UI FPS. Existing playback stats and copy report retained.
Connect 3: same trusted LAN QR, 15 min HTTP session, authenticated POST status, seek percentage and allowlisted speed. Status refresh every 5 s when visible. Optional current title off by default; excluded in incognito when state known. No thumbnail, queue management, encrypted permanent pairing or LAN integration test. Privacy toggle revokes current web session; existing YouTube pairing untouched.
Cinema: exposes existing screen-off timeout in system settings; actual display support varies. New HDR/AFR/OLED algorithms and persistent queue not included.
Storage: deletes only own verified-*.apk files older than 48h in update cache; automatic if free space below 256 MiB at launch, manual available. No general cache purge or user data deletion.
Backup: per-profile local snapshot of 14 TubeBridge playback flags and requested device profile. Manual save/restore, optional auto-overwrite when playback flags/profile change. No accounts, tokens, history, files or full app backup. Not external backup; survives normal same-signature update, not app data deletion.
Developer Lab: on-demand runtime snapshot in existing settings. No active codec benchmarks or hidden debug functions.
Privacy: explicit web remote enable/disable, disconnect, optional title; diagnostic output no identifiers, no uploads. Existing incognito retained; not whole-app privacy audit.
TV layouts, intro, home/player/keyboard/card resources and builder untouched. New settings use existing dialogs. Version/signing unchanged.
Validation: 35 pure Java policy assertions, Java 8 syntax parse of 75 Java files, XML parse 36, JS syntax check, simulated status/seek/speed/up/back/volume/toggle browser requests. No full Android compile, device test, real benchmark or GitHub change. Screenshot from HTML with simulated response, not a TV screenshot.
