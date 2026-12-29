# Cookies 2.4.2 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.2/Cookies-2.4.2.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

**On 1.30.0 or newer?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- Stronger blocking with uBlock Origin's own scripts, and **Hide a part** for whatever bothers you on a page.
- Reading view, Translate, sliding along the address bar to change tabs, and pages that run to the edge of the screen.
- Downloads wait for Wi-Fi or a time you choose and go on when the connection returns.
- Shields and Filters on one page with clear folders, a faster start, and an offline game. See the [changelog](../CHANGELOG.md#242).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52528828804) checked [revision b0e8ce0](https://github.com/Bhasmaasur/Cookies/tree/b0e8ce0b13d14cf6141195ce1b6eea5075e7c4e3), tagged `v2.4.2`. The published APK was built from the same app source in a separate run and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `108`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 575 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 and 16 emulators | Browsing, Hide a part, Shields, the reading view, downloads, accounts, the game, starts and animations, without a crash of Cookies |
| The end of a page | On test pages, buttons at the bottom stay in reach, the page runs on to the edge when they go, and a chat bubble moves up above the bar. YouTube asked the emulator to sign in, so its video page was only checked without a playing video. |
| Update from an older version | Installed over 2.1.0 on the emulator, both signed with a test key. The bookmark and theme stayed. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.2/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52531415736) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.4.2.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.2/Cookies-2.4.2.apk) | 122,794,169 | `ce34b2e058e3dc107910c6e5f276f1717ac0f3d010503a81c66e7715f00b0869` |
| [Cookies-2.4.2-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.2/Cookies-2.4.2-source.zip) | 17,745,753 | `83bb67c1e7a00a2e3fa6228523a4592241ff40df9422ecc5bfe12dcea58e55e4` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
