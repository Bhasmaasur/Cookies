![Pencil sketch of Bhasmaasur drawing the Cookies Browser icon on an Android phone, with a ringed cookie planet above the title.](docs/cookies-android.png)

# Cookies for Android

Cookies is an Android browser with tracker blocking, private tabs, tab groups and a download manager. It renders websites with Android System WebView. Choose a light, dark or black theme and move the address bar within thumb reach.

[Releases](https://github.com/Bhasmaasur/Cookies/releases) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) · [Version history](CHANGELOG.md) · [Build guide](docs/BUILD.md)

*The illustrated home page shows sample counts with Privacy stats turned on.*

## Installing Cookies

Use the latest **published stable release** for Android 10 or newer on an ARM phone. If there is no stable APK on the Releases page, the build is still being prepared. A source ZIP cannot be installed as an app.

1. Open **Releases**, select the stable version and download the file named **Cookies** ending in **.apk**.
2. Open that file and review Android’s installation prompt. Only allow a source you trust. You can revoke the install permission afterwards.
3. Open Cookies. To make it the browser for links, choose **Settings → Make Cookies your default browser**.

**Moving from 1.20.0?** This release starts a new signing identity. Keep your old copy while you [transfer your bookmarks and settings](docs/MIGRATION.md). Future updates within the new release line use the same Cookies certificate.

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

## Updating inside the app

Open **Settings → Cookies → Check for updates**. A newer version shows its download size. Tap **Download**, wait for the signature check, then tap **Install** and follow Android’s prompts. You can turn on **Check daily for app updates** to see an alert on the home screen. Daily checks never download a new app automatically.

The updater reads the latest stable release from this public repository. Before offering installation, it checks the file size, SHA-256 digest, Android app ID, version, and signing certificate. [Public signing certificate](signing/Cookies.crt)

## What to expect

Keep Android System WebView current. Some sites limit sign-in or playback in embedded browsers. Site protections and local blocklists cannot guarantee safety or anonymity. Save media only when you have permission. Performance varies by device, connection and site.

See the [build and release guide](docs/BUILD.md), [test checklist](docs/TESTING.md) and [third-party notices](licenses/THIRD_PARTY.md). The project’s original distribution notes specify GPL version 3 for distribution with the linked components. [GPL version 3 text](licenses/GPL-3.0.txt)
