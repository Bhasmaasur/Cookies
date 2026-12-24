<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/cookies_app_icon.png" alt="Cookies" width="92">
</p>

<h1 align="center">Cookies for Android</h1>

<p align="center">
  Browse in private tabs, organise downloads and keep listening when you switch apps.<br>
  <strong><a href="#your-privacy">No developer tracking</a> · No Cookies account required</strong>
</p>

<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk"><img src="docs/badges/download-apk.svg" width="234" height="48" alt="Download Cookies 1.22.0 APK"></a>
</p>

<!-- The test count is tied to the linked run for 1.22.0. Update the count, version and link together. -->
<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/actions/runs/51436148873"><img src="docs/badges/android-tests.svg" alt="Cookies 1.22.0 passed 300 Android tests"></a>
  <a href="PRIVACY.md#when-the-app-connects"><img src="docs/badges/shields.svg" alt="Shields block ads and trackers"></a>
  <a href="#try-these-first"><img src="docs/badges/colours.svg" alt="Customize with 20 accent colours"></a>
</p>

<p align="center">
  <a href="#grabber"><img src="docs/badges/grabber.svg" alt="Grabber — find media and files on a page"></a>
  <a href="#download-from-a-link"><img src="docs/badges/download-link.svg" alt="Download from a link — paste a file or page link"></a>
  <a href="#whatsapp-status-downloads"><img src="docs/badges/whatsapp-status.svg" alt="WhatsApp Status downloads — save photos and videos you’ve viewed"></a>
</p>

<p align="center">
  <a href="CHANGELOG.md"><img src="docs/badges/test-build.svg" alt="Test build 1.22.0"></a>
  <a href="#installing-cookies"><img src="docs/badges/android.svg" alt="Android 10 and newer"></a>
  <a href="app/build.gradle.kts"><img src="docs/badges/arm.svg" alt="ARM 32-bit and 64-bit"></a>
</p>

<p align="center">
  <a href="build.gradle.kts"><img src="docs/badges/kotlin.svg" alt="Kotlin 2.1.21"></a>
  <a href="app/src/main/java/app/cookies/browser/ui/CustomizeScreen.kt"><img src="docs/badges/compose.svg" alt="Jetpack Compose UI"></a>
  <a href="#what-to-expect"><img src="docs/badges/webview.svg" alt="Android System WebView"></a>
</p>

<p align="center">
  <a href="#installing-cookies"><strong>Install</strong></a> ·
  <a href="PRIVACY.md">Privacy</a> ·
  <a href="SECURITY.md">Security</a> ·
  <a href="docs/BUILD.md">Build&nbsp;guide</a>
</p>

![Pencil sketch of Bhasmaasur drawing the Cookies Browser icon on an Android phone, with a ringed cookie planet above the title.](docs/cookies-android.png)

## Your privacy

**Cookies doesn’t report your identity, searches or browsing history to its developer, Bhasmaasur.** The app doesn’t tell the developer how many people use it, how often you open it or how long you browse.

The sketch shows sample counts. Your own **Privacy stats** stay on your phone. Turn on **Customize → Privacy stats** to see what Cookies blocked.

Websites and search providers still receive requests. The [privacy guide](PRIVACY.md) explains what stays on your phone, which services Cookies contacts and how to change those settings.

## Installing Cookies

[**Download Cookies-1.22.0.apk**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) · [Release notes](https://github.com/Bhasmaasur/Cookies/releases/tag/v1.22.0) · [Checksums](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/SHA256SUMS.txt)

This signed test build supports ARM phones running Android 10 or newer. You can install it over Cookies 1.21.x without uninstalling the app.

1. Sign in to GitHub with an account that has access to this private repository.
2. Tap **Download APK** above. If the link opens in a browser where you’re signed out, sign in there or open the [release page](https://github.com/Bhasmaasur/Cookies/releases/tag/v1.22.0) and select **Assets → Cookies-1.22.0.apk**. The ZIP files contain source code.
3. Open the downloaded APK and review Android’s installation prompt. Tap **Install** or **Update**. If you granted permission to install apps from this source, you can revoke it afterwards.

To open links in Cookies by default, choose **Settings → Make Cookies your default browser**.

**Moving from 1.20.0?** Keep your old copy while you [transfer your bookmarks and settings](docs/MIGRATION.md). Cookies 1.21.0 and later use a different Android app ID and signing certificate.

## Downloads

Cookies saves files to **Downloads → Cookies** on your phone. Only save media you have permission to keep.

### Grabber

On a web page, open **⋮ → Grabber** to find pictures, videos, audio and files. Press and hold an item to preview it. Select one or more items and tap **Download**.

### Download from a link

Copy a link, then open **⋮ → Download from a link** and tap **Paste**. Tap **Download** for a direct file link or **Find** to see what’s available on a page. On supported sites, you can choose the video quality or save just the audio.

### WhatsApp Status downloads

1. View the photo or video in WhatsApp first. Cookies can only show statuses that are still on your phone.
2. In Cookies, open **⋮ → Download from a link → Status**. The first time, select WhatsApp’s `.Statuses` folder and allow access.
3. Select the photos and videos you want and tap **Save**, or tap **Save all**.

## Try these first

| To do this | Where to tap |
| --- | --- |
| Copy a link without common campaign tags | Open the menu or hold a link and choose **Copy clean link** when offered. The original copy option stays available. |
| Tune blocking for a site | Tap the shield in the address bar. |
| Open an isolated tab | Choose **New private tab** on supported WebView versions. |
| Pause or resume a file | Choose **Downloads**. The server must support resuming. |
| Group related pages | In the tab switcher, drag one tab onto another and hold. |
| Choose a search engine | Open **Settings → Search engine**. Suggestions are optional. |
| Play media outside the browser | Play a video or music with sound and leave Cookies. Use the media controls to pause or resume. Support varies by site and phone. |
| Pick a colour | Open **Customize → Accent colour** and tap one of 20 colours. |
| Change the layout | Open **Customize** to move the address bar or choose System, Light, Dark or Night. |

## Updating inside the app

Private test builds are available from [GitHub Releases](https://github.com/Bhasmaasur/Cookies/releases). The in-app updater checks for public stable releases.

Once a stable release is public, open **Settings → Cookies → Check for updates**. A newer version shows its download size. Tap **Download**, wait for the signature check, then tap **Install** and follow Android’s prompts. You can turn on **Check daily for app updates** to see an alert on the home screen. Daily checks never download a new app automatically.

Before offering installation, Cookies checks the file size, SHA-256 digest, Android app ID, version and signing certificate. [Public signing certificate](signing/Cookies.crt)

## What to expect

Cookies uses Android System WebView to display sites. Keep WebView up to date. Some sites limit sign-in or playback in embedded browsers. Site protections and local blocklists cannot guarantee safety or anonymity. Performance varies by device, connection and site.

See the [build and release guide](docs/BUILD.md), [test checklist](docs/TESTING.md) and [third-party notices](licenses/THIRD_PARTY.md). The project’s original distribution notes specify GPL version 3 for distribution with the linked components. [GPL version 3 text](licenses/GPL-3.0.txt)
