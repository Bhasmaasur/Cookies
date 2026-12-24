# Cookies 1.27.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/Cookies-1.27.0.apk) · [Installation guide](../README.md#installing-cookies)

This signed APK updates GitHub versions 1.23 to 1.26 on ARM phones with Android 10 or newer. Open the APK and tap **Update**, or use **Settings → About Cookies → Check for updates**. For older test builds, [install the stable app separately](MIGRATION.md).

## What changed

- Grabber groups repeated links and identical image previews. Search by name, format, quality or site. Sort results, review selected items and preview versions. **Select best** chooses one recommended version per visible result. Downloading remains a separate step.
- The GitHub build checks for stable updates when you open or return to Cookies and about every minute during normal browsing. The prompt waits for a clear screen. Automatic checks skip private tabs and Tor.
- Nine new app icons bring the total to 14. Try Holi, Diwali, Glacier, Lava, Sakura, Pirate, Ghost, Honey or Neon in **Customize → App icon**.
- A shorter About page keeps credits under **Licences**. Downloads now shows only controls and their hints.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51625749497) used [revision 2571c47](https://github.com/Bhasmaasur/Cookies/tree/2571c477889647bb2e8e4170c7e82119bb195a14), tagged `v1.27.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and its version code is `93`.

| Check | Result for 1.27.0 |
| --- | --- |
| Android unit and simulated UI tests | 329 passed, 0 failed. The F-Droid-only test ran separately and passed. |
| Update policy and clean links | 46 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Upgrade from 1.26.0 | Same app ID and signer, higher version code, package accepted by the existing updater checks |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.27.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/Cookies-1.27.0.apk) | 119,033,057 | `640952510b9b49e7b69560029ff952c765a0f93611425bbfca9546311d493854` |
| [Cookies-1.27.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/Cookies-1.27.0-source.zip) | 13,360,108 | `e2503b7d20c35c19a151ec2457ab95add88a2b2c1398937a5b82362ef32668b3` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
