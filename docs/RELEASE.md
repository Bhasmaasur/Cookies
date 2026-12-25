# Cookies 1.30.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/Cookies-1.30.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 119 MB

**Coming from 1.29.0 or older?** This version has a new signing key, because the old one was lost. Android can't install it over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- [Grabber](GUIDE.md#grabber) shows each video, picture and file once. Tap it to choose the quality, size or format. The best one is already chosen.
- [Download from a link](GUIDE.md#download-from-a-link) has a new screen with video and audio, resolutions up to 4K, sound formats and advanced options.
- Streams that send picture and sound separately are saved with their sound.
- Security fixes for downloads, links, uploads and saved passwords. See the [changelog](../CHANGELOG.md#1300).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51853724444) used [revision d20867a](https://github.com/Bhasmaasur/Cookies/tree/d20867a67816858ffa969eb834ba457b301893e4), tagged `v1.30.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `96`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 390 passed, 0 failed. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | 33 page tests, 13 clean-link checks and 46 update checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 emulator | The release build opened Grabber and saved videos, streams, a picture, documents and direct links from test pages |
| Media engine | 14 combinations of quality, sound format, subtitles, trimming and headers passed on a computer with yt-dlp 2026.12.12. The emulator can't run the engine, so it hasn't been tested on a phone as part of these checks. |
| Signature | APK Signature Scheme v3 verified against the [new certificate](../signing/Cookies.crt) |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/SHA256SUMS.txt) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.30.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/Cookies-1.30.0.apk) | 119,254,581 | `876ef12eec751ba1ace7a2cd5b590b9e81f31e7be826cca1672fda74181ec7bf` |
| [Cookies-1.30.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/Cookies-1.30.0-source.zip) | 14,196,687 | `ef70dc70c4f68c320e4335b7c637d7625053922e649ab511a386d00670798d24` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
