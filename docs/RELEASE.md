# Cookies 1.24.0 for Android · Stable release

[**Download the signed APK**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.24.0/Cookies-1.24.0.apk) · [Installation guide](../README.md#installing-cookies)

Cookies 1.24.0 updates the stable 1.23.0 app on ARM phones running Android 10 or newer. Open **Settings → About Cookies → Check for updates**, or open the APK above and tap **Update**. If you have 1.22.0 or an older test build, [install the stable app separately](MIGRATION.md).

## What changed

- In **Settings → Customize → Colour mixer**, tap **Background colour** or **Accent colour**. Both now have continuous gradients in place of preset grids.
- Drag along the rainbow to pick a hue. Move across the gradient for intensity and vertically for brightness, or type an exact six-digit hex colour.
- Preview the combination before tapping **Apply**. **Cancel** or Back discards the draft. **Default → Apply** resets the selected colour.
- Saved choices from 1.23.0 remain available. A custom background stays the same across themes. Photos stay in place, and text and icons adjust for contrast.

## Downloads to try

- On a page, use [Grabber](../README.md#grabber) to preview and select several files at once.
- Use [Download from a link](../README.md#download-from-a-link) with a direct file link or a supported video page.
- Open [Status](../README.md#whatsapp-status-downloads) to save WhatsApp photos and videos you’ve viewed and have permission to keep.

## Verification

The [Android build](https://github.com/Bhasmaasur/Cookies/actions/runs/51552837690) used [revision 2aff153](https://github.com/Bhasmaasur/Cookies/tree/2aff15344d0eff7fc5da499c180dbbbb505a2b8b), tagged `v1.24.0`. The app ID is `io.github.bhasmaasur.cookies.browser` and its version code is `90`.

| Check | Result for 1.24.0 |
| --- | --- |
| Android unit and simulated UI tests | 306 passed, 0 failed, 0 skipped |
| Update policy and clean links | 43 updater checks and 13 link checks passed |
| Page scripts, release build and Android lint | Completed successfully |
| Android signing | APK Signature Scheme v3 verified against the [stable certificate](../signing/Cookies.crt) |
| Upgrade from 1.23.0 | Same app ID and signer, higher version code, package accepted by the existing updater checks |
| Release downloads | APK and source ZIP matched the [published checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.24.0/SHA256SUMS.txt) |

These are automated and file checks. See the [phone test checklist](TESTING.md) for separate device and in-place update tests.

| File | Size in bytes | SHA-256 |
| --- | ---: | --- |
| [Cookies-1.24.0.apk](https://github.com/Bhasmaasur/Cookies/releases/download/v1.24.0/Cookies-1.24.0.apk) | 118,761,980 | `785c9b1fdf6dae286571b6bb8322b0a6f342ff7910cab06de8b656b7465984bf` |
| [Cookies-1.24.0-source.zip](https://github.com/Bhasmaasur/Cookies/releases/download/v1.24.0/Cookies-1.24.0-source.zip) | 12,211,904 | `21f902fd3d67902ec5ab2ae7dce8a06b1a12f11c0ff45b84f147a82d710951fd` |

[Check the APK](../SECURITY.md#checking-a-build) · [Build instructions](BUILD.md) · [Third-party sources and notices](../licenses/THIRD_PARTY.md) · [Privacy guide](../PRIVACY.md)
