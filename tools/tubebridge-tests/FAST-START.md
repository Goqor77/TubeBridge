# TubeBridge Fast Start — Hamato Yoshi

Base: main 96679dd1 (1.0.4 / versionCode 23); verified original blobs for all 3 modified Java files.
- Automatic medium buffer: 1.8 seconds Lite, 1.5 seconds Balanced/Performance on validated unmetered links reporting at least 10 Mbps; otherwise original 2.5 seconds. Android network estimate is not a CDN speed test. Evaluated at player creation. Manual buffers and 5-second rebuffer threshold unchanged. Applies to sources using this player, including live in medium mode; explicit low-buffer mode unchanged.
- Reject late format callbacks after request replacement or release. Existing prefetch cancellation remains in place.
- ADB tag TubeFastStart records format_ms and prepare_to_ready_ms (READY is not first rendered frame), without URLs or IDs.
- No layouts, theme, intro, signing, workflow, version fields or other sources replaced. This is a small overlay, not a full project.
- To publish, bump stfdroid versionName/versionCode from 1.0.4/23 to 1.0.5/24 if still current. Tag only after successful push; existing release signing secrets required. Do not reuse a published tag.
- Host-side policy tests only; Android build and physical TV benchmark not performed. Compare same videos at same quality on same network, and monitor rebuffer frequency. Revert if playback stalls increase.
