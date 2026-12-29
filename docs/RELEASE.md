# Cookies 2.4.6 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.6/Cookies-2.4.6.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

## What's new

- Uploads and downloads keep going behind another tab, in another app and with the screen off.
- Files that only a page can fetch arrive faster, and downloads are lighter on the phone.
- A steadier screen: the loading line, pull to refresh, sheets, the list of tabs and the shield in the address bar.
- Fixed: a wrong password for a router is asked for again, **Listen** no longer gets stuck, and **Grabber** previews come back after a dropped connection. See the [changelog](../CHANGELOG.md#246).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52633375313) checked [revision 6b1e0a5](https://github.com/Bhasmaasur/Cookies/tree/6b1e0a5167e5526d5095402cdb6e3a157a8768fb), tagged `v2.4.6`. The published APK comes from that same run and was then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `112`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 601 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. Two runs of the revision before failed in one video test. The fault was in how the tests are set up, not in the app, and is repaired in this revision. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Phones and emulators | Not recorded for this version before it was published. Uploads in the background depend on the phone most, so try those first (see the [device checklist](TESTING.md)). |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt) |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.6/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52636711709) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.4.6.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.6/Cookies-2.4.6.apk) | 122,810,553 | `85ae500b059aec1401ea45d78cfdaf5fa3c4772aa9abaecb58fdd34c3b1633f2` |
| [Cookies-2.4.6-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.6/Cookies-2.4.6-source.zip) | 18,102,884 | `516ed7c6aa5fb2e1177552fbb962da3b5dd527120b8d323bca4467e20f14b2e7` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
