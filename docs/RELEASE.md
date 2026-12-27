# Cookies 2.2.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.0/Cookies-2.2.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 122 MB

**On 1.30.0 or 2.1.0?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- Sunflower is the new logo. If you chose another icon, you keep it.
- Slide YouTube's video down to watch it on its own on a black screen.
- Links open without tracking codes, websites can't reach your home network, and your phone is harder to recognise.
- The page runs to the bottom of the screen. Hold a button there for more.
- Night is always black and Dark always dark. Smoother animations throughout. See the [changelog](../CHANGELOG.md#220).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52089998295) checked [revision 9e9fbf3](https://github.com/Bhasmaasur/Cookies/tree/9e9fbf37359e8db761466cf53d16b1a9dc3e64b3), tagged `v2.2.0`. The published APK was built from the same app source in a separate run and then signed. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `102`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 455 passed, 0 failed. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks and update checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Android 14 emulator | Browsing, Grabber, downloads, accounts, looks and animations were checked on 2.2.0 |
| Bank websites | 18 banks and payment services opened on an Android 16 emulator, among them SBI, HDFC, ICICI, Axis and Kotak. PNB and Union Bank didn't answer from the test network, so they weren't checked. |
| YouTube slide | Checked on a page built like YouTube's. YouTube doesn't play videos on the emulator. |
| Update from 2.1.0 | Installed over 2.1.0 on the emulator, both signed with a test key. The bookmark stayed. |
| Media engine | The emulator can't run the engine, so it hasn't been tested on a phone as part of these checks. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.0/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52092233591) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.2.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.0/Cookies-2.2.0.apk) | 121,768,834 | `ec69d6abd719a6c8a6efd1d8aa0e782443a3f8a08c6fa415c154823fb27376c2` |
| [Cookies-2.2.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.2.0/Cookies-2.2.0-source.zip) | 16,858,921 | `e3abd0b878a50140c7f2bb8c846e00d48c0f08420d4831f677ccfb757fedb628` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
