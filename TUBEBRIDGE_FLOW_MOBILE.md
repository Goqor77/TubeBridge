# TubeBridge 1.0.4 — Flow-inspired mobile UI

Base: TubeBridge 1.0.3, commit ce91b24610e450f6d5a6441b3ecc742d94ccaeae.
Design reference: Flow (https://github.com/Flow-Tube/Flow), supplied archive Flow-main.zip, especially Assets/Home.jpeg and Assets/Library.jpeg. Flow's GPLv3 source and assets have not been copied into this patch; mobile UI is implemented independently in the existing TubeBridge Java view.

- Black background, rounded thumbnails, outlined category pills, channel initials, vector icons, five bottom tabs (Home, Shorts, Music, Subs, Library).
- Library uses available existing sections; search and playback use existing TubeBridge presenters. Settings shortcut opens existing settings section. No notification button or fake counts.
- New standard Android launcher entry TubeBridge Mobile explicitly selects mobile mode; normal launcher still detects automatically. No new Leanback launcher entry. A menu item clears the explicit preference. Force-stop/reopen if switching from a previously running TV screen.
- Version name 1.0.4, code 23. Signing, APK workflow, TV layouts, player layouts, startup animation, accounts and package ID are not edited.

Validation: JDK compiler parser Java 8 syntax check on source set, XML parsing, existing 16-case device classifier test. Android Gradle build and device UI testing not performed here. No signed APK supplied. First stage only: mobile player, Shorts swipe player, dedicated music player, avatars from channel service, Continue Watching lane and mini-player are not ported. In the library only enabled existing sections are shown. Reference screenshots are not screenshots of TubeBridge.

Build: apply the ZIP at repository root, inspect git diff, commit/push main, run TubeBridge APK Builder on main. Use ARM64 on Android phone. Do not publish tag until device testing.
