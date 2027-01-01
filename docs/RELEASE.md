# Cookies 2.5.1 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.1/Cookies-2.5.1.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

## What's new

- **Opening a link on a page no longer closes the app.** Some sites ask the browser to open their links unseen before you tap one. Tapping such a link could make the phone's web engine close the whole app. Cookies now opens a page only when you do.
- **The report after Cookies was closed by the phone** now says which part failed. Nothing is sent by itself. See the [changelog](../CHANGELOG.md#251).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/53104806618) checked [revision a3acc30](https://github.com/Bhasmaasur/Cookies/tree/a3acc309c3e3d440ae2034c60c9b9be5bb7f1cc2), tagged `v2.5.1`. It also made the published APK, which was then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `115`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 626 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 15 emulator with WebView 159 | A tap on a link that the site had opened ahead, after the site had asked to turn off the ad blocker: 2.5.0 closed 3 out of 3 times, and 2.5.1 stayed open 3 out of 3 times. 2.5.1 also opened 20 other links without closing. Both were test builds, and each stopped answering once on an emulator. Everything else was last opened on an emulator with 2.5.0. |
| Update from an older version | Not repeated on an emulator. 2.5.1 changes nothing in how your bookmarks, settings and other data are stored. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt) |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.1/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/53108781546) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.5.1.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.1/Cookies-2.5.1.apk) | 122,835,356 | `c1dcf06826cc64d61c09d54783ab6f8dfa71b35004d96ad0f504335c40c4885a` |
| [Cookies-2.5.1-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.1/Cookies-2.5.1-source.zip) | 19,586,294 | `53c46758a9bc1c1528df7e500a302968f551c33763c643a8793ef6e2a2277cb5` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
