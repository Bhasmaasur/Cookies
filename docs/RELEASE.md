# Cookies 2.3.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.3.0/Cookies-2.3.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 122 MB

**On 1.30.0 or newer?** Open the APK and tap **Update**. Your bookmarks and settings stay.

**Coming from 1.29.0 or older?** Versions from 1.30.0 on have a new signing key, because the old one was lost. Android can't install them over your old Cookies. [Save your bookmarks, settings and passwords first](MIGRATION.md#from-129-or-older).

## What's new

- Search with another engine just once: tap Brave, Google, YouTube or DuckDuckGo above the keyboard while you type.
- Get a newer video engine under **Settings → Downloads**, without waiting for a new Cookies.
- Download from a link reads YouTube much faster, shows the title and picture first, and has a way back from See files and WhatsApp Status. See the [changelog](../CHANGELOG.md#230).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/52146523220) checked [revision 5567b9a](https://github.com/Bhasmaasur/Cookies/tree/5567b9a7f63e5776e36b00ac18c51612f0d5392b), tagged `v2.3.0`. The published APK is that build's, signed by the owner. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `104`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 501 passed, 0 failed. The F-Droid variant test passed separately. |
| Page scripts, link and updater checks | Page tests, clean-link checks, update checks and engine signature checks passed |
| Android build | Release build, lint and F-Droid build completed successfully |
| Search icons | On Android 14 and 16 emulators: each layout, sideways, a small screen, large text, private tabs and with Tor connected |
| Video engine | On a real phone, a YouTube video was saved and the engine updated in Settings, with a test copy of the same code. On an emulator, a damaged engine and one that didn't start were replaced by the built-in one. |
| Update from an older version | Installed over 2.2.1 and 1.30.0 on the emulator, all signed with a test key. The bookmark, history, theme and search engine stayed. |
| Signature | APK Signature Scheme v3 verified against the [certificate](../signing/Cookies.crt), the same as 1.30.0 |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v2.3.0/SHA256SUMS.txt) in an [automatic check](https://github.com/Bhasmaasur/Cookies/actions/runs/52149719463) |

These checks were automated, apart from the real phone. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-2.3.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v2.3.0/Cookies-2.3.0.apk) | 121,846,769 | `31767c6bdc6db580b60de9269869111a528b9fbc22d810719193d48261ede9fc` |
| [Cookies-2.3.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v2.3.0/Cookies-2.3.0-source.zip) | 16,957,150 | `35c9497207070e6d7f61618d88e5f6214081105bd48e743ee471ab9a41a824c8` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
