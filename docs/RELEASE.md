# Cookies 1.23.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.23.0/Cookies-1.23.0.apk) · [Installation guide](../README.md#installing-cookies)

This is the first stable version for 32-bit and 64-bit ARM phones running Android 10 or newer.

**Using an earlier test version?** Install the APK directly. Keep your old copy for its passwords and active sign-ins. The stable version uses a separate Android ID and signing certificate. [Move your bookmarks and settings](MIGRATION.md).

## What changed

- Settings opens to nine folders. Tap **Search**, **Customize**, **Accounts & passwords**, **Security**, **Privacy & Tor**, **Shields**, **Downloads**, **Library & backup** or **About Cookies**. Back takes you to the folder list.
- In **Settings → Customize**, choose one of nine background colours or **Default**. The colours adapt to light, dark and night themes. A home photo stays in place. The 20 accent colours control buttons and highlights separately.
- For future stable versions, open **Settings → About Cookies → Check for updates**. Optional daily checks are off by default.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51545588915) used [revision d1a01a7](https://github.com/Bhasmaasur/Cookies/tree/d1a01a7c41b2f28088a2cc8177d276cdc9031611), tagged `v1.23.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and its version code is `89`.

| Check | Result for 1.23.0 |
| --- | --- |
| Android unit and simulated UI tests | 303 passed, 0 failed, 0 skipped |
| Update policy and clean links | 43 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.23.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.23.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.23.0/Cookies-1.23.0.apk) | 118,745,596 | `4f1944c7f4b8abb8b1d483bbfb72c3a978a98f7754c2de8262108721dbf6e1d9` |
| [Cookies-1.23.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.23.0/Cookies-1.23.0-source.zip) | 12,007,960 | `a2d7b72884526e6b374a7d5afeae87ee33000493bb978bcb487686cb8577a317` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
