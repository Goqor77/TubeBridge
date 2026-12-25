TubeBridge — Smart Playback / maintenance patch (Hamato Yoshi)
Base: TubeBridge 1.0.0 + TV Experience Update. Not an APK.
This is a cumulative patch of the previous TV Experience update, not a full repository.
Apply over a clean TubeBridge 1.0.0 repository with working APK Builder.
No changes to home/player layouts, icons, themes, startup or keyboard in this increment.
No changes to signing, application version or GitHub workflow.

New (Settings > Player):
- Smart playback: local position checkpoints every 30 seconds during eligible playback; on pause; uses existing state store. Skips live, previews, incognito and remote-history-disabled sessions.
- Accelerated seek: repeated dedicated media rewind/fast-forward keys only, if handled by the existing glue. Single presses use the existing 5/10 sec setting. D-pad navigation unchanged.
- Skip silence (off by default, when audio pipeline supports it). Applies from next normal video, not live or Shorts; not a loudness compressor.
- Reconnect: defer network recovery during known disconnects, check every five seconds for up to two minutes per wait, cancel on pause/new video/release. Uses existing reload path. Not proof of network recovery on every device.
- Playback diagnostics (process counters, includes previews): decoder name, dropped video frames, buffering starts, player errors, reconnect reload requests. No remote upload.
- Sleep timer: monotonic clock, no repeated expiration actions. Existing inactivity timer semantics retained.
- Disk thumbnail cache: 10 MB default/low RAM; 16 or 32 MB with sufficient free space, no bitmap memory cache increase.

Already present in upstream/previous patches: player quality controls, resume, seek previews, chapters notification, sleep timer, screen dim/off, AFR, remote device link, Lite Mode. These are retained; not newly implemented or validated here.
Not implemented: custom local QR browser remote; new automatic quality algorithm; automatic loudness compression; Ambient Mode; true interface FPS measurement; full crash recovery; separate Cinema mode; changes to home categories, continue watching row, card sizes, button transparency or layouts. Visual changes deliberately deferred. No full Android build in this environment (SDK and Git submodules missing).

Validation: 19 pure Java regression checks; javac parse of 10 changed Java files (not Android type checking); two new XML files parsed; protected resources identical to TV Experience archive; ZIP integrity.

Device tests: build via existing GitHub Actions; test normal playback + Shorts/live, 5/10 sec single presses, long press dedicated media keys, pause and reopen, disconnect/reconnect, silence opt-in PCM and passthrough, sleep timer, Lite mode, and diagnostics. Check that screenshot appearance matches previous build. Note: if prior TV Experience patch was not installed, this archive also includes those earlier UI changes as agreed in that version.
