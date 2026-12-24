# Cookies 1.25.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.25.0/Cookies-1.25.0.apk) · [Installation guide](../README.md#installing-cookies)

Cookies 1.25.0 updates the stable 1.23 and 1.24 apps on ARM phones running Android 10 or newer. Open the APK and tap **Update**, or use **Settings → About Cookies → Check for updates**. If you have 1.22.0 or an older test build, [install the stable app separately](MIGRATION.md).

## What changed

- A small **Update available** pop-up shows the version and file size for future stable updates. It works on the home page and on ordinary browsing tabs.
- Tap **Update** to download from GitHub. After Cookies verifies the APK, choose **Install** and confirm with Android.
- **Later** pauses reminders for that release for 24 hours. You can still check manually in **Settings → About Cookies**.
- Automatic checks run daily by default while Cookies is open. They skip private tabs and Tor. Existing opt-outs carry over. Turn checks off in **Settings → About Cookies**.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51557483581) used [revision 4d7d5a6](https://github.com/Bhasmaasur/Cookies/tree/4d7d5a65aaf9ba5da22389222d865fd80a09e2a9), tagged `v1.25.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and its version code is `91`.

| Check | Result for 1.25.0 |
| --- | --- |
| Android unit and simulated UI tests | 312 passed, 0 failed, 0 skipped |
| Update policy and clean links | 43 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Upgrade from 1.24.0 | Same app ID and signer, higher version code, package accepted by the existing updater checks |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.25.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.25.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.25.0/Cookies-1.25.0.apk) | 118,766,076 | `3a7a36a56a2acdce980e795c08934e22b7f28b118130e6481144bea4a15da850` |
| [Cookies-1.25.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.25.0/Cookies-1.25.0-source.zip) | 12,429,865 | `fc78890ca10e07552edc4c837df073dbc6551131c564ab0db20e7e946a9e6923` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
