# Cookies 1.26.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.26.0/Cookies-1.26.0.apk) · [Installation guide](../README.md#installing-cookies)

This signed APK updates GitHub versions 1.23 to 1.25 on ARM phones with Android 10 or newer. Open the APK and tap **Update**, or accept the pop-up in 1.25. For older test builds, [install the stable app separately](MIGRATION.md).

## What changed

- Choose Classic, Christmas, New Year, Orbit or Matcha in **Customize → App icon**. The launcher and the browser use the same design.
- Home rotates Sanskrit passages with English meanings, short lessons and quotes. The new readings are bundled for offline use.
- Night starts black even if System has a custom background. You can set a separate Night background.
- Accounts can pick up a matching profile picture on supported provider pages. Choose **Sync profile photo** to retry, or use initials or your own picture.
- Shields can hide the floating sign-up banner on public Instagram posts and profiles. Instagram still controls what needs a login.

- Cookies is now licensed under the GNU GPL, version 3. The license texts of bundled components are included.
- Builds made for F-Droid ask before checking GitHub for updates, and daily checks start off there. The version from GitHub works as before.
- The bundled yt-dlp can be built from source with `tools/build-ytdlp.sh`.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51608693596) used [revision b9c2ae3](https://github.com/Bhasmaasur/Cookies/tree/b9c2ae369cfbc4438ff634742cec1a5e7c18dbdb), tagged `v1.26.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and its version code is `92`.

| Check | Result for 1.26.0 |
| --- | --- |
| Android unit and simulated UI tests | 318 passed, 0 failed. The F-Droid-only test ran separately and passed. |
| Update policy and clean links | 46 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Upgrade from 1.25.0 | Same app ID and signer, higher version code, package accepted by the existing updater checks |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.26.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.26.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.26.0/Cookies-1.26.0.apk) | 118,848,224 | `37491fca084eb6e77c82ffd25582b63a2e6fece3043d16bf20b0cf4643cef8cd` |
| [Cookies-1.26.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.26.0/Cookies-1.26.0-source.zip) | 13,160,162 | `faecb64394f9cc384488dd6738e26700d95c30bc72d8586a969037875e1b41d7` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
