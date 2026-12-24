<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/cookies_app_icon.png" alt="Cookies" width="92">
</p>

<h1 align="center">Cookies for Android</h1>

<p align="center">
  Block trackers, save media and keep listening when you switch apps.<br>
  <strong><a href="#your-privacy">No developer tracking</a> · No Cookies account needed</strong>
</p>

<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/Cookies-1.27.0.apk"><img src="docs/badges/download-apk.svg" width="234" height="48" alt="Download Cookies 1.27.0 APK"></a>
</p>

<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/releases/tag/v1.27.0"><img src="docs/badges/test-build.svg" alt="Stable release 1.27.0"></a>
  <a href="#installing-cookies"><img src="docs/badges/android.svg" alt="Android 10 and newer"></a>
  <a href="app/build.gradle.kts"><img src="docs/badges/arm.svg" alt="ARM 32-bit and 64-bit"></a>
</p>

<p align="center">
  <a href="#installing-cookies"><strong>Install</strong></a> ·
  <a href="#downloads">Downloads</a> ·
  <a href="#your-privacy">Privacy</a> ·
  <a href="#updating-inside-the-app">Updates</a>
</p>

<!-- The test count is tied to the linked run for 1.27.0. Update the count, version and link together. -->
<p align="center">
  <a href="https://github.com/Bhasmaasur/Cookies/actions/runs/51625749497"><img src="docs/badges/android-tests.svg" alt="Cookies 1.27.0 passed 329 automated Android tests"></a>
  <a href="#your-privacy"><img src="docs/badges/shields.svg" alt="Shields block ads and trackers"></a>
  <a href="#try-these-first"><img src="docs/badges/colours.svg" alt="Mix your own accent and background colours"></a>
</p>

<p align="center">
  <a href="#grabber"><img src="docs/badges/grabber.svg" alt="Grabber — find media and files on a page"></a>
  <a href="#download-from-a-link"><img src="docs/badges/download-link.svg" alt="Download from a link — paste a file or page link"></a>
  <a href="#whatsapp-status-downloads"><img src="docs/badges/whatsapp-status.svg" alt="WhatsApp Status downloads — save photos and videos you’ve viewed"></a>
</p>

![Pencil sketch of Bhasmaasur drawing the Cookies Browser icon on an Android phone, with a ringed cookie planet above the title.](docs/cookies-android.png)

## Installing Cookies

[**Download Cookies-1.27.0.apk**](https://github.com/Bhasmaasur/Cookies/releases/download/v1.27.0/Cookies-1.27.0.apk) · [Release notes](docs/RELEASE.md) · [Verify the APK](SECURITY.md#checking-a-build)

**Cookies 1.27.0 is a stable release.** It runs on 32-bit and 64-bit ARM phones with Android 10 or newer. The download is about 119 MB.

**Already using Cookies 1.23–1.26?** Open the APK and tap **Update**. Keep your existing copy installed. If you haven’t seen an alert yet, open **Settings → About Cookies → Check for updates**. The faster alerts start after you install 1.27.

**On 1.22.0 or an older test version?** Keep your old copy. The stable app installs alongside it under a new Android ID and signing certificate. [Move your bookmarks and settings](docs/MIGRATION.md). Passwords and active sign-ins stay in the old copy.

1. Tap **Download APK** above. On the [release page](https://github.com/Bhasmaasur/Cookies/releases/tag/v1.27.0), select **Assets → Cookies-1.27.0.apk**.
2. Open the APK from Downloads and tap **Install**. If you allow installation from this source, you can turn that permission off afterwards.
3. Tap **Open** and look for the nine folders in **Settings**. To open links in Cookies, choose **Settings → About Cookies → Make Cookies your default browser**.

## Your privacy

**Cookies doesn’t tell its developer, Bhasmaasur, who you are, what you browse, how often you open the app or how long you use it.** GitHub counts file downloads. Cookies sends no active-user counts or usage reports.

- The **Shields** feature blocks ads and trackers using local filter lists. Tap the shield in the address bar to change blocking for a site. The counts in the sketch are examples. Turn on **Customize → Privacy stats** to see your own counts, which stay on your phone.
- **Search suggestions** can send text to your search engine as you type. **Connect to sites early** can contact sites before you open them. Both start on in normal tabs. Turn them off under **Settings → Search**.
- **Private tabs** use separate browser storage on supported devices. Downloads, bookmarks and copied text can remain after you close a tab.

See the [privacy guide](PRIVACY.md) for details about websites, Tor, quotes, crash reports, backups and permissions.

## Downloads

Cookies saves files to **Downloads → Cookies** on your phone. Only save media you have permission to keep.

### Grabber

Open **⋮ → Grabber** on a page to find videos, pictures, audio and files. If a video loads only when it plays, start it and tap **Scan again**.

1. **Narrow the list.** Tap the search icon to look for a name, site, format or quality such as **1080p**. Use **Filter and sort** to order by quality, file size, name or page order, or to show just the items with multiple versions.
2. **Choose the version.** Repeated links and matching image previews are grouped when possible. Tap the quality label on a video or the number on a picture to compare versions. Press and hold an item to preview it.
3. **Review before downloading.** Tap **Select best** to mark one recommended version per visible item. Earlier selections outside the filter stay selected. Tap the selection count at the bottom to review all your picks. Tap **Download** to start.

Quality depends on the resolution, bitrate and file details each site provides. Some copies may still appear separately.

<details>
<summary>See Grabber with two videos selected</summary>

<p align="center">
  <img src="docs/grabber.png" width="290" alt="Grabber showing two selected videos and their quality options in a simulated Android test">
</p>

</details>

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
| Choose a search engine | Open **Settings → Search → Search engine**. You can turn suggestions off under **Search**. |
| Play media outside the browser | Play a video or music with sound and leave Cookies. Use the media controls to pause or resume. Support varies by site and phone. |
| Check protections for important sites | Open **Settings → Security** to review extra protection, screenshot blocking and warnings about lookalike sites. |
| Mix an accent or background | In **Settings → Customize → Colour mixer**, tap **Accent colour** or **Background colour**. |
| Restore a colour | Open its mixer, tap **Default** and then **Apply**. |
| Back up bookmarks | Open **Settings → Library & backup → Export settings & bookmarks**. Keep the file private. |
| Change the layout | Open **Customize** to move the address bar or choose System, Light, Dark or Night. |

### Choose your Cookies icon

<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/cookies_app_icon.png" alt="Classic" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_christmas.webp" alt="Christmas" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_newyear.webp" alt="New Year" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_orbit.webp" alt="Orbit" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_matcha.webp" alt="Matcha" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_holi.webp" alt="Holi" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_diwali.webp" alt="Diwali" width="60">
  <br>
  <img src="app/src/main/res/drawable-nodpi/biscuit_glacier.webp" alt="Glacier" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_lava.webp" alt="Lava" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_sakura.webp" alt="Sakura" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_pirate.webp" alt="Pirate" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_ghost.webp" alt="Ghost" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_honey.webp" alt="Honey" width="60">
  <img src="app/src/main/res/drawable-nodpi/biscuit_neon.webp" alt="Neon" width="60">
</p>

Open **Settings → Customize → App icon** to choose from 14 designs. Holi, Diwali, Glacier, Lava, Sakura, Pirate, Ghost, Honey and Neon are new in 1.27. The browser changes immediately. Some launchers take a moment to refresh.

### Read something new

The home page rotates motivational quotes, short lessons and Sanskrit excerpts from the Bhagavad Gita, Rig Veda and Upanishads. Each passage has a source reference and a short English meaning. The lessons and verses work offline and are updated with Cookies releases. Turn the rotation off under **Customize → Quotes**.

<details>
<summary>Sources for the Sanskrit readings</summary>

The English lines are brief interpretations written for Cookies. Some passages are excerpts. The links below open reference texts outside the app.

- Bhagavad Gita [2.47](https://vedabase.io/en/library/bg/2/47/), [4.38](https://heritage.iitk.ac.in/SBG/4.38/read) and [6.5](https://heritage.iitk.ac.in/SBG/6.5)
- Rig Veda [1.89.1](https://sa.wikisource.org/wiki/ऋग्वेद%3A_सूक्तं_१.८९) and [10.191.2](https://sa.wikisource.org/wiki/ऋग्वेदः_सूक्तं_१०.१९१)
- [Brihadaranyaka 1.3.28](https://sa.wikisource.org/wiki/बृहदारण्यकोपनिषद्भाष्यम्), [Taittiriya 1.11](https://heritage.iitk.ac.in/TTU/section/419/read?script=IAST) and [Mundaka 3.1.6](https://heritage.iitk.ac.in/MNU/3.1.6)

</details>

### Your profile photo

On supported account pages, Cookies can use the picture labelled with the same email you saved. For an existing account, tap its picture, open the account details and select **Sync profile photo**. If a site keeps its picture private, choose one from your gallery. **Use initials instead** stops automatic photo updates for that account.

### Public Instagram pages

With **Shields → Hide cookie notices & pop-ups** enabled, Cookies can hide the floating sign-up banner over visible Instagram posts. Private profiles, login screens and server limits still apply.

### Mix your own colours

In **Customize**, choose the background or accent. Pick a hue on the rainbow, then move across the gradient for intensity and up or down for brightness. Or enter a six-digit hex code such as #7550D8. Check the live preview and tap **Apply**. **Cancel** keeps the old colour.

System, Light and Dark share your mixed background. Night starts black and keeps a separate background if you choose one there. Tap **Default → Apply** to follow the theme again. A home photo stays in place. Picking a new accent turns off automatic photo matching.

<details>
<summary>See Customize and the gradient mixer</summary>

<p align="center">
  <img src="docs/background-colours.png" width="290" alt="Customize with the colour mixer and app icons">
  <img src="docs/colour-mixer.png" width="290" alt="Live preview, colour gradient, rainbow hue control and hex input">
</p>

Screens from simulated Android tests. [View the Settings folders](docs/settings-folders.png).

</details>

## Updating inside the app

[Install the stable app separately](#installing-cookies) if you use 1.22.0 or earlier. Once you have 1.23.0 or later, use the built-in updater.

Starting with 1.25, Cookies shows an **Update available** pop-up with the version and file size when it finds a newer stable release. You can stay in your current tab.

- Tap **Update** to download from GitHub. Cookies checks the size, SHA-256 checksum, app ID, version and signing certificate. Tap **Install** and confirm with Android.
- Tap **Later** to pause reminders for that version for 24 hours. A different release can still appear. You can always check manually under **Settings → About Cookies → Check for updates**.

**Automatic update alerts** start on in the GitHub build and respect your saved choice. From 1.27, Cookies checks when you open or return to the app and about once a minute during normal browsing. Quick app switches share a check. The pop-up waits while you type, use a menu or play media.

Automatic checks pause when Cookies is closed, in private tabs or while Tor is on. Network problems or GitHub request limits can delay alerts. Turn them off in **Settings → About Cookies**. [How update checks work](PRIVACY.md)

## What to expect

Cookies uses Android System WebView. Keep Android and WebView up to date. Some websites limit sign-in, media downloads or background playback. Filtering and private tabs cannot guarantee safety or anonymity.

[Report a bug](https://github.com/Bhasmaasur/Cookies/issues/new?template=bug.yml) with your Cookies, Android and WebView versions. Leave out personal details. For sensitive concerns, follow the [security reporting guide](SECURITY.md).

## Build and test

<p align="center">
  <a href="build.gradle.kts"><img src="docs/badges/kotlin.svg" alt="Kotlin 2.1.21"></a>
  <a href="app/src/main/java/app/cookies/browser/ui/CustomizeScreen.kt"><img src="docs/badges/compose.svg" alt="Jetpack Compose UI"></a>
  <a href="#what-to-expect"><img src="docs/badges/webview.svg" alt="Android System WebView"></a>
</p>

[Build guide](docs/BUILD.md) · [F-Droid guide](docs/FDROID.md) · [Test checklist](docs/TESTING.md) · [Changelog](CHANGELOG.md) · [Third-party notices](licenses/THIRD_PARTY.md) · [GPL v3 text](licenses/GPL-3.0.txt)

The [1.27.0 build](https://github.com/Bhasmaasur/Cookies/actions/runs/51625749497) passed 329 automated Android tests, including simulated UI tests. The [release record](docs/RELEASE.md#verification) lists the checks and the exact source revision. Real phone checks are tracked separately.

## License

Copyright © 2026 Bhasmaasur

Cookies is free software. You can use, study, share and change it under the [GNU General Public License, version 3](LICENSE) (`GPL-3.0-only`). It comes with no warranty.

Bundled components, filter lists, fonts and search engine logos keep their own terms. One filter list, Peter Lowe’s, doesn’t allow commercial use. See the [third-party notices](licenses/THIRD_PARTY.md).
