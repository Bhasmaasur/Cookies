# Cookies 2.1.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.1.0/Cookies-2.1.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 122 MB

**On 1.30.0?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- Every screen is redrawn in liquid glass, with a new logo and home page.
- 80 app icons, and each one changes the look of the whole app. See [Choose your Cookies icon](GUIDE.md#choose-your-cookies-icon).
- [Grabber](GUIDE.md#grabber) combines copies of the same picture, looks for the full-size original and has a new **Filter and sort**.
- The address bar no longer lists past searches and visited sites. Protection for bank, payment and password sites is always on.
- Faster downloads from the start. See the [changelog](../CHANGELOG.md#210).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51957217025) checked [revision 1c672ee](https://github.com/Bhasmaasur/Cookies/tree/1c672eedd162a8b1ec2481c1c75401af192fa5e7), tagged `v2.1.0`. The published APK comes from the same app source, built in [an earlier run](https://github.com/Bhasmaasur/Cookies/actions/runs/51937968453) and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `100`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 431 passed, 0 failed, 1 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, 13 clean-link checks and 46 update checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 emulator | 18 of the 80 looks, browsing, Grabber and downloads were checked on 2.1.0. Three home page drawings got a small fix for sideways screens after that. |
| Update from 1.30.0 | Installed over 1.30.0 on the emulator, both signed with a test key. The bookmark stayed. |
| Media engine | The emulator can't run the engine, so it hasn't been tested on a phone as part of these checks. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.1.0/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/51958588819) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.1.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.1.0/Cookies-2.1.0.apk) | 121,657,917 | `43d02dd8885126a217846985c67f7cec3424f5047f4420bc1f374163b0a68bbc` |
| [Cookies-2.1.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.1.0/Cookies-2.1.0-source.zip) | 17,947,523 | `b31b2b6381ac5251121a12f50bcd57a01b3b4221ee8f40b453a9b29326873e43` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
