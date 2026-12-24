# Cookies 1.22.0 for Android · Pre-release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) · [Installation guide](../README.md#installing-cookies)

This test build supports 32-bit and 64-bit ARM phones running Android 10 or newer. It updates Cookies 1.21.x in place.

**Already using 1.20.0?** Keep the old app installed. Export settings and bookmarks there, install this release as a separate app, and import your backup. Passwords and active sign-ins stay in the old copy. [Migration guide](https://github.com/Bhasmaasur/Cookies/blob/v1.22.0/docs/MIGRATION.md)

## What changed

- Security opens directly to the banking controls. The device status card is gone.
- Find future stable versions in **Settings → Cookies → Check for updates**. Optional daily checks alert you when a new version is available. You decide when to download and install.
- Choose **Copy clean link** to remove common tracking tags without changing the page.
- Private tabs use a separate session and stop when WebView cannot isolate it. Private searches keep normal history out of suggestions.
- Search suggestions, early connections and home quotes start on. Saved choices are preserved. Suggestions and early connections stay off in private tabs and Tor.
- Customize now offers 20 accent colours. Switches, tabs and gestures share the same gentle tap.
- Background playback is built in. You can pause or resume from the media controls on supported sites and devices.
- History saving waits for a short pause between changes. Clearing data invalidates earlier history reads and cached search suggestions.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51436148873) used [revision 74e292f](https://github.com/Bhasmaasur/Cookies/tree/74e292fcf47e03a351c43353c58c9670fa9a3cc7), tagged `v1.22.0`. The app ID is `io.github.bhasmaasur.cookies` and its version code is `88`.

| Check | Result for 1.22.0 |
| --- | --- |
| Android unit and simulated UI tests | 300 passed, 0 failed, 0 skipped |
| Update policy and clean links | 41 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [Cookies certificate](../signing/Cookies.crt) |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.22.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) | 118,737,404 | `726dc64581436137ca131f077c387361b18f75972ac5f91d721a1a4712f11c06` |
| [Cookies-1.22.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0-source.zip) | 10,405,011 | `377d3e38e3c4e458acafb0e51570fd70f6b624b686793c9a7d821082a892ea0c` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
