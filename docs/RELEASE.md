# Cookies 1.28.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.28.0/Cookies-1.28.0.apk) · [Install](GUIDE.md#installing-cookies) · [Verify](../SECURITY.md#checking-a-build)

Android 10 or newer · ARM 32-bit and 64-bit · 119 MB

Already on Cookies 1.23–1.27 from GitHub? Open the APK and tap **Update**. Keep your existing browser installed. If you use the older 1.22.0 test app, [install the stable app separately](MIGRATION.md).

## Download from a link

Open **⋮ → Download from a link** and tap **Paste**. Tap **Download** for a direct file or **Find** to look through a page.

- [Files](GUIDE.md#download-from-a-link) appear separately from the video quality picker. Filter by type, including photos, GIFs, PDFs, other documents and archives. Save individual files or a group of images.
- Cookies recognises more download buttons, embedded PDFs, responsive images and links without file extensions. GIFs retain their original bytes.
- Switch to **Video & audio** for player options. For content that appears after scrolling or playing, open the page in Cookies and try [Grabber](GUIDE.md#grabber).

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51666014964) used [revision ddcf58d](https://github.com/Bhasmaasur/Cookies/tree/ddcf58dccb9f98612268f862c76b3911f1fb18fa), tagged `v1.28.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and the version code is `94`.

| Check | Result |
| --- | --- |
| Android unit and simulated UI tests | 338 passed, 0 failed. The F-Droid variant test passed separately. |
| File handling | Tested mixed page results, filters, redirects, a two-frame GIF and byte-for-byte transfers with a local test server |
| Link and updater checks | 13 clean-link checks and 46 update checks passed |
| Android build | Page tests, release build, lint and F-Droid build completed successfully |
| Signature | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Update from 1.27.0 | Same package and certificate, higher version code and no added permissions. The previous updater accepts this release. |
| Public downloads | APK and source ZIP matched the [checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.28.0/SHA256SUMS.txt) |

These checks were automated. See the [device checklist](TESTING.md) for hands-on tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.28.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.28.0/Cookies-1.28.0.apk) | 119,041,249 | `04e8d2b93f1995abe5249661ff6b7c70034e72e066edd3fef556c3fbb08f5ed1` |
| [Cookies-1.28.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.28.0/Cookies-1.28.0-source.zip) | 14,049,768 | `a0484f19e55b6b520f687846983260bd99f405b9cae14abac20d3a77e839ff8e` |

[Build instructions](BUILD.md) · [Third-party notices](../licenses/THIRD_PARTY.md) · [Privacy](../PRIVACY.md)
