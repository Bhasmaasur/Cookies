# Cookies 2.2.1 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.1/Cookies-2.2.1.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 122 MB

**On 1.30.0 or newer?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- Choose several files at once when a website takes more than one.
- Uploads go on at full speed when you leave Cookies or the screen turns off.
- Passkeys, off at first, for password managers that accept Cookies. See the [changelog](../CHANGELOG.md#221).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52112638243) checked [revision 8c0a9b8](https://github.com/Bhasmaasur/Cookies/tree/8c0a9b801b2e3856c5d23d2e790d29ce0a8d4adb), tagged `v2.2.1`. The published APK was built from the same app source in a separate run and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `103`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 462 passed, 0 failed. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks and update checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 emulator | Browsing, Grabber, downloads, accounts, looks and animations were checked on 2.2.1 |
| Uploads | On an Android 16 emulator, three picked files arrived together. A 100 MB file kept its full speed with Cookies in the background and with the screen off, where 2.2.0 stopped after about ten seconds. |
| Passkeys | With the switch on, GitHub offers a passkey. Signing in with one hasn't been tested. |
| Update from an older version | Installed over 2.1.0 on the emulator, both signed with a test key |
| Media engine | The emulator can't run the engine, so it hasn't been tested on a phone as part of these checks. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.1/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52114042611) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.2.1.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.1/Cookies-2.2.1.apk) | 121,768,834 | `22e67d248e43144798e76645f9c7055086281b1dc3910f82f298637f157310f2` |
| [Cookies-2.2.1-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.1/Cookies-2.2.1-source.zip) | 16,867,688 | `504d4afb318c873d976d4dfcd2cf211388a19c76ca7f08ea8ebea191a49bf861` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
