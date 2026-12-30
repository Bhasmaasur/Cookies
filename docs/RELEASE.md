# Cookies 2.4.7 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.7/Cookies-2.4.7.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

## What's new

- Many tabs and windows: only a handful of pages stay awake at once, so they don't use up the phone's memory. The others load when you go to them.
- Cookies keeps fewer pages awake when the phone has little memory left. If the phone closes Cookies while you're using it, the next start tells you why.
- [Cookie Roll](GUIDE.md#play-without-the-internet), the game for when there's no internet, is harder: birds that fly low, high or dive, and dinosaurs that run at you. See the [changelog](../CHANGELOG.md#247).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52708071527) checked [revision 81510a3](https://github.com/Bhasmaasur/Cookies/tree/81510a3fc45f1a38def0201be8dfdcb48785c6c8), tagged `v2.4.7`. The published APK comes from that same run and was then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `113`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 616 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Phones and emulators | Not recorded for this version before it was published. The limit on awake pages was tested in a simulated phone with 31 tabs, and with random opening and closing. How much memory pages take depends on the phone, so try many tabs first (see the [device checklist](TESTING.md)). |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt) |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.7/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52710146588) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.4.7.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.7/Cookies-2.4.7.apk) | 122,822,841 | `6fb03fe490df6346bee1c816b4ee051189bbea7dcf0d8b2205a2cc5502608091` |
| [Cookies-2.4.7-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.7/Cookies-2.4.7-source.zip) | 18,120,749 | `a3f9aa81ce1f8512a9398e0c28329c1ebc015349e396f4568957330b325cbf8b` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
