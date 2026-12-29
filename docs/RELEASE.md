# Cookies 2.4.5 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.5/Cookies-2.4.5.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 123 MB

**On 1.30.0 or newer?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- One clear icon for each folder in Shields, and everything against ads in one folder.
- Fixed: on Android 14 and older, Cookies could close by itself as it started, if the phone was changing its colours at that moment. See the [changelog](../CHANGELOG.md#245).

New in 2.4.2, just before: stronger blocking, **Hide a part**, a reading view, Translate and patient downloads. See [all of it](../CHANGELOG.md#242).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52607171939) checked [revision 8e39da7](https://github.com/Bhasmaasur/Cookies/tree/8e39da7d8d78c1eb55e39edfa9326e55c60d5da4), tagged `v2.4.5`. The published APK was built from the same app source in a separate run and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `111`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 577 passed, 0 failed, 2 skipped. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 and 16 emulators | Browsing, Hide a part, Shields, the reading view, downloads, accounts, the game, starts and animations, without a crash of Cookies. Two runs were repeated: one emulator updated its Google services in the middle, which closes the apps using them, and one was overloaded just after it was switched on. |
| Starting while the phone changes its colours | On an Android 14 emulator, Cookies closed by itself in 10 of 42 starts without the fix and in none of 42 with it. On Android 16 it never closed, with or without it. |
| Update from an older version | Installed over 2.1.0 on the emulator, both signed with a test key. The bookmark and theme stayed. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.5/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52610621620) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.4.5.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.5/Cookies-2.4.5.apk) | 122,794,169 | `d6cc78d8a488927b1ce3e5aff9f2ce63046ebfe11dd2985861b21506855d2621` |
| [Cookies-2.4.5-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.4.5/Cookies-2.4.5-source.zip) | 18,062,213 | `a65c440b4db92dffe09c998a693eab90cee0f2277ef007c8ea7236378fb78592` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
