# Cookies 2.5.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.0/Cookies-2.5.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

## What's new

- A new logo, **Sky**: a white cookie on a blue sky.
- The whole app wears it. By day there's a light blue sky with the sun and white clouds. In the dark themes there are stars, and the white cookie on the home page is the moon.
- The logo is in every place now: notifications, the update window, the offline page and [Cookie Roll](GUIDE.md#play-without-the-internet), the media player, the settings, the reading view and the page for a blocked site.
- Whoever chose another icon keeps it. Sunflower is still one of the [81 icons](GUIDE.md#choose-your-cookies-icon). See the [changelog](../CHANGELOG.md#250).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52881817559) checked [revision ddac74e](https://github.com/Bhasmaasur/Cookies/tree/ddac74eb1165202255a4239c223ee524e7f80f9f), tagged `v2.5.0`. The published APK was built from the same app source in a separate run and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `114`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 623 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 and 16 emulators | The new look by day and at night, notifications, the update window, icons, browsing, Hide a part, Shields, downloads, accounts, the game, starts and animations, without a crash of 2.5.0. The logo in the media player, the reading view and on the page for a blocked site was not opened on an emulator. Two runs were repeated because of the emulator or the old version on it. |
| Update from an older version | Installed over 2.1.0 on the emulator, both signed with a test key. The bookmark and theme stayed. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt) |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.0/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52885229421) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.5.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.0/Cookies-2.5.0.apk) | 122,835,356 | `c97493a11c0aa12cb9edb9b8313b83f6152131cb238383ba75b9796182bf5844` |
| [Cookies-2.5.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.0/Cookies-2.5.0-source.zip) | 19,862,746 | `9e9eb7918ed0787fedf71e62792fcdbbf72f24c0be9fe747f1ae404ccfd4ee64` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
