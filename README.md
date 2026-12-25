<div align="center">
  <img src="smarttubetv/src/stfdroid/res/mipmap-nodpi/app_banner.png" alt="TubeBridge — Android TV" width="320" />
  <h1>TubeBridge</h1>
  <p><strong>A TV-first video experience</strong></p>
  <p>Developed by Hamato Yoshi</p>

  ![Version](https://img.shields.io/badge/version-1.0.0--RC-ff0033?style=flat-square)
  ![Platform](https://img.shields.io/badge/platform-Android%20TV%20%7C%20Google%20TV-3ddc84?style=flat-square)
  ![Architecture](https://img.shields.io/badge/architecture-ARM32%20%7C%20ARM64-555555?style=flat-square)
  [![APK Builder](https://github.com/Goqor77/TubeBridge/actions/workflows/tubebridge-apk.yml/badge.svg)](https://github.com/Goqor77/TubeBridge/actions/workflows/tubebridge-apk.yml)
  [![License: MIT](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)

  [Releases](https://github.com/Goqor77/TubeBridge/releases) · [APK Builder](https://github.com/Goqor77/TubeBridge/actions/workflows/tubebridge-apk.yml) · [Report an issue](https://github.com/Goqor77/TubeBridge/issues)
</div>

## About TubeBridge

TubeBridge is an independent open-source video client for Android TV and Google TV, based on [SmartTube](https://github.com/yuliskov/SmartTube). The project aims to combine a familiar, YouTube-inspired television interface with flexible playback controls and advanced settings.

**Release status:** 1.0.0 is a release candidate. The redesigned source code still requires a successful Android build and testing on real TV devices. TubeBridge is not an official YouTube or Google application.

## Features

| Experience | Features in the project |
| --- | --- |
| Interface | Collapsible navigation, rounded thumbnails, focus animations, redesigned settings |
| Playback | Updated control layout, quality and speed selection, subtitles, audio tracks |
| Video formats | Inherited support for up to 8K, HDR and 60 fps on compatible hardware |
| Personalization | Six visual themes: YouTube Dark, AMOLED, Light, Graphite, Black Gold and Midnight |
| Performance | Smart Auto, Standard and Lite modes |
| Extras | Inherited SponsorBlock, background playback, account features and remote control |
| Updates | Manual GitHub Releases update check; installation through Android |

Feature availability depends on the device, video format and upstream service compatibility. New UI and playback changes have not yet been validated on a TV.

## Screenshots

Actual screenshots of TubeBridge will be added after the release candidate has been built and tested on Android TV. The banner above is TubeBridge's own branding, not a screenshot of the running application.

## Download and install

Check [TubeBridge Releases](https://github.com/Goqor77/TubeBridge/releases) for published, tested releases. Until one is available, developers can build the release candidate using the workflow below.

| APK variant | Architecture |
| --- | --- |
| Universal | ARM32 + ARM64 (recommended when unsure) |
| ARM32 | armeabi-v7a |
| ARM64 | arm64-v8a |

Transfer the APK to your television and open it using a file manager or the Android package installer. Grant installation permission only to the trusted app used for installation. Verify the APK checksum and signing certificate against independently trusted release information. Keep Android security protections enabled.

The project targets Android-based televisions and TV boxes. Samsung Tizen, LG webOS and Apple tvOS are not supported. Compatibility with individual TV models still requires testing.

## Build from source

```bash
git clone --recurse-submodules https://github.com/Goqor77/TubeBridge.git
cd TubeBridge
git submodule update --init --recursive
```

### GitHub Actions

1. Open [TubeBridge APK Builder](https://github.com/Goqor77/TubeBridge/actions/workflows/tubebridge-apk.yml).
2. Select **Run workflow** on the `main` branch.
3. After a successful run, open **Summary → Artifacts**.
4. Download the appropriate APK artifact and extract the ZIP archive.

The workflow is configured to build Universal, ARM32 and ARM64 variants, generate SHA-256 checksums, and verify APK package metadata and signatures.

### Local development

Use JDK 17, the Android SDK, the required NDK (`21.0.6113669`) and the Gradle wrapper.

```bash
./gradlew :smarttubetv:assembleStfdroidDebug
```

Windows: `gradlew.bat :smarttubetv:assembleStfdroidDebug`.

### Release signing

Without signing secrets the workflow produces test/debug APKs, not public releases. Persistent signing uses the repository's private Actions secrets: `TUBEBRIDGE_KEYSTORE_BASE64`, `TUBEBRIDGE_STORE_PASSWORD`, `TUBEBRIDGE_KEY_ALIAS`, `TUBEBRIDGE_KEY_PASSWORD`. Never commit signing keys or passwords. Keep a secure backup of the release key. Android requires compatible signatures to update an existing installation.

## Roadmap

- Complete the home-screen categories and dedicated continue-watching experience.
- Improve the full-screen Shorts player, TV search keyboard and channel pages.
- Verify navigation, video playback, themes and Lite mode on ARM32 and ARM64 devices.
- Publish signed, tested releases and actual application screenshots.

## Security and upstream attribution

SmartTube's original developer reported a past compromise of their development environment. This was an upstream incident, not a confirmed TubeBridge incident. See the [original upstream notice](https://github.com/yuliskov/SmartTube) for context. TubeBridge has not undergone an independent security audit; a successful build or a checksum alone does not establish that an APK is safe. Report suspected TubeBridge security issues privately if possible.

TubeBridge is a fork of **[SmartTube](https://github.com/yuliskov/SmartTube)**. Credit for the original application and its core functionality belongs to yuliskov and the upstream contributors. TubeBridge-specific branding and modifications are developed under the name **Hamato Yoshi**.

The original [MIT license](LICENSE), copyright notices and applicable third-party dependency licenses are retained. YouTube, Android and Google TV are trademarks of their respective owners. This project is independent and is not affiliated with or endorsed by Google or YouTube.
