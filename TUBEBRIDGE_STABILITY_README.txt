TubeBridge — Stability & Diagnostics Update | Hamato Yoshi
Cumulative patch on top of the installed TubeBridge 1.0.0 project (not a full project or APK).
Apply to repository root; do not replace the existing APK Builder or signing configuration.
Version remains 1.0.0 for compatibility with the current workflow.
Settings > Player > Playback diagnostics: completed buffering durations, error types, device memory, ABI, connection transport, copy report. Counters include previews and are process-local. No identifiers, URLs, account data, automatic upload, or Internet speed test. Report copy is manual; device snapshot lines are English. Java heap is not total process RAM.
No home/player layout, icons, startup animation or keyboard changes relative to Smart Playback.
Validation: 18 diagnostics checks and 19 existing policy checks using javac; XML parsing, ZIP checks and byte comparison. Android build and device validation not performed. Smart Quality, remote QR, advanced audio, automatic updates and other roadmap items are not implemented in this stage.
