<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/cookies_app_icon.png" alt="Cookies" width="92">
</p>

<h1 align="center">Cookies for Android</h1>

<p align="center">
  Block trackers, save media and keep listening when you switch apps.<br>
  <strong><a href="#your-privacy">No developer tracking</a> · No Cookies account needed</strong>
</p>

<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk"><img src="docs/badges/download-apk.svg" width="234" height="48" alt="Download Cookies 1.22.0 APK"></a>
</p>

<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/releases/tag/v1.22.0"><img src="docs/badges/test-build.svg" alt="Test build 1.22.0"></a>
  <a href="#installing-cookies"><img src="docs/badges/android.svg" alt="Android 10 and newer"></a>
  <a href="app/build.gradle.kts"><img src="docs/badges/arm.svg" alt="ARM 32-bit and 64-bit"></a>
</p>

<p align="center">
  <a href="#installing-cookies"><strong>Install</strong></a> ·
  <a href="#downloads">Downloads</a> ·
  <a href="#your-privacy">Privacy</a> ·
  <a href="#updating-inside-the-app">Updates</a>
</p>

<!-- The test count is tied to the linked run for 1.22.0. Update the count, version and link together. -->
<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/actions/runs/51436148873"><img src="docs/badges/android-tests.svg" alt="Cookies 1.22.0 passed 300 automated Android tests"></a>
  <a href="#your-privacy"><img src="docs/badges/shields.svg" alt="Shields block ads and trackers"></a>
  <a href="#try-these-first"><img src="docs/badges/colours.svg" alt="Customize with 20 accent colours"></a>
</p>

<p align="center">
  <a href="#grabber"><img src="docs/badges/grabber.svg" alt="Grabber — find media and files on a page"></a>
  <a href="#download-from-a-link"><img src="docs/badges/download-link.svg" alt="Download from a link — paste a file or page link"></a>
  <a href="#whatsapp-status-downloads"><img src="docs/badges/whatsapp-status.svg" alt="WhatsApp Status downloads — save photos and videos you’ve viewed"></a>
</p>

![Pencil sketch of Bhasmaasur drawing the Cookies Browser icon on an Android phone, with a ringed cookie planet above the title.](docs/cookies-android.png)

## Installing Cookies

[**Download Cookies-1.22.0.apk**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) · [Release notes](docs/RELEASE.md) · [Verify the APK](SECURITY.md#checking-a-build)

**1.22.0 is a pre-release** for ARM phones running Android 10 or newer. The download is about 119 MB. It can update a signed Cookies 1.21.x installation in place.

1. Tap **Download APK** above. If you’re on the [release page](https://github.com/Bhasmaasur/Cookies/releases/tag/v1.22.0), choose **Assets → Cookies-1.22.0.apk**. The ZIP files contain source code.
2. Open the APK from your phone’s Downloads folder and tap **Install** or **Update**. If Android asks for permission to install from this source, you can turn it off again afterwards.
3. To open links in Cookies, go to **Settings → Make Cookies your default browser**.

**Moving to 1.23.0?** The stable app installs separately. [Keep your old copy while moving bookmarks and settings](docs/MIGRATION.md). For the 1.22.0 test app see the [older instructions](https://github.com/Bhasmaasur/Cookies/blob/v1.22.0/docs/MIGRATION.md).

## Your privacy

**Cookies doesn’t tell its developer, Bhasmaasur, who you are, what you browse, how often you open the app or how long you use it.** GitHub counts file downloads. Cookies sends no active-user counts or usage reports.

- The **Shields** feature blocks ads and trackers using local filter lists. Tap the shield in the address bar to change blocking for a site. The counts in the sketch are examples. Turn on **Customize → Privacy stats** to see your own counts, which stay on your phone.
- **Search suggestions** can send text to your search engine as you type. **Connect to sites early** can contact sites before you open them. Both start on in normal tabs. Turn them off under **Settings → Search**.
- **Private tabs** use separate browser storage on supported devices. Downloads, bookmarks and copied text can remain after you close a tab.

See the [privacy guide](PRIVACY.md) for details about websites, Tor, quotes, crash reports, backups and permissions.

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
| Group related pages | In the tab switcher, hold a tab, drag it onto another and release when it lights up. |
| Choose a search engine | Open **Settings → Search engine**. You can turn suggestions off under **Search**. |
| Play media outside the browser | Play a video or music with sound and leave Cookies. Use the media controls to pause or resume. Support varies by site and phone. |
| Check protections for important sites | Open **Settings → Security** to review extra protection, screenshot blocking and warnings about lookalike sites. |
| Pick a colour | Open **Customize → Accent colour** and tap one of 20 colours. |
| Change the layout | Open **Customize** to move the address bar or choose System, Light, Dark or Night. |

## Updating inside the app

Cookies checks for **stable releases**. While only pre-releases are available, the app can say “No public release is available yet.” Find test builds on [GitHub Releases](https://github.com/Bhasmaasur/Cookies/releases).

When a newer stable version is available, open **Settings → Cookies → Check for updates**, tap **Download**, then **Install**. Cookies checks the file size, SHA-256 checksum, app ID, version and signing certificate. Android asks you to approve installation.

**Check daily for app updates** is off by default. Turn it on for a home page alert. Daily checks skip private tabs and Tor. You still choose when to download.

## What to expect

Cookies uses Android System WebView. Keep Android and WebView up to date. Some websites limit sign-in, media downloads or background playback. Filtering and private tabs cannot guarantee safety or anonymity.

[Report a bug](https://github.com/Bhasmaasur/Cookies/issues/new?template=bug.yml) with your Cookies, Android and WebView versions. Leave out personal details. For sensitive concerns, follow the [security reporting guide](SECURITY.md).

## Build and test

<p align="center">
  <a href="build.gradle.kts"><img src="docs/badges/kotlin.svg" alt="Kotlin 2.1.21"></a>
  <a href="app/src/main/java/app/cookies/browser/ui/CustomizeScreen.kt"><img src="docs/badges/compose.svg" alt="Jetpack Compose UI"></a>
  <a href="#what-to-expect"><img src="docs/badges/webview.svg" alt="Android System WebView"></a>
</p>

[Build guide](docs/BUILD.md) · [Test checklist](docs/TESTING.md) · [Changelog](CHANGELOG.md) · [Third-party notices](licenses/THIRD_PARTY.md) · [GPL v3 text](licenses/GPL-3.0.txt)

The [1.22.0 build](https://github.com/Bhasmaasur/Cookies/actions/runs/51436148873) passed 300 automated Android tests, including simulated UI tests. The [release record](docs/RELEASE.md#verification) lists the checks and the exact source revision. Real phone checks are tracked separately.
