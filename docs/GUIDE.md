# Cookies user guide

[Cookies home](../README.md) · [Install](#installing-cookies) · [Downloads](#downloads) · [Shortcuts](#quick-reference) · [Icons](#choose-your-cookies-icon) · [Game](#play-without-the-internet) · [Updates](#updating-inside-the-app)

## Installing Cookies

[**Download Cookies-2.5.1.apk**](https://github.com/Bhasmaasur/Cookies/releases/download/v2.5.1/Cookies-2.5.1.apk) · [Release notes](RELEASE.md) · [Verify the APK](../SECURITY.md#checking-a-build)

**Cookies 2.5.1 is a stable release.** It runs on 32-bit and 64-bit ARM phones with Android 10 or newer. The download is about 123 MB.

**Already on 1.30.0 or newer?** Open the APK and tap **Update**, or use the update prompt in the app. Your bookmarks and settings stay.

**On 1.29 or older?** Android can't install the new version over your old Cookies, because its signing key was lost and replaced. The update prompt in the old app fails too. [Save your data and move](MIGRATION.md#from-129-or-older) first. Versions before 1.30.0 can no longer be downloaded, so save what you need before you remove the old app.

1. On the [release page](https://github.com/Bhasmaasur/Cookies/releases/tag/v2.5.1), select **Assets → Cookies-2.5.1.apk**.
2. Open the APK from Downloads and tap **Install**. If Android asks, allow installation from this source. You can turn that permission off afterwards.
3. Tap **Open** and look for the eight folders in **Settings**. To open links in Cookies, choose **Settings → About Cookies → Make Cookies your default browser**.

## Your privacy

**Cookies doesn’t tell its developer, Bhasmaasur, who you are, what you browse, how often you open the app or how long you use it.** GitHub counts file downloads. Cookies sends no active-user counts or usage reports.

- The **Shields** feature blocks ads and trackers using local filter lists. Tap the shield in the address bar to change blocking for a site. Turn on **Customize → Privacy stats** to see your own counts, which stay on your phone.
- **Links open without tracking codes.** Parts of an address that tell a site who you are, such as `fbclid` and `gclid`, are taken off first. Links that lead through a click counter open the page they're meant for.
- **Websites can't reach your home network.** A page can't look for your router, printer or cameras.
- **Search suggestions** can send text to your search engine as you type. **Connect to sites early** can contact sites before you open them. Both start on in normal tabs. Turn them off under **Settings → Search**. Past searches and visited sites appear under the address bar only if you turn on **Show history in search** there.
- **Private tabs** use separate browser storage on supported devices. Downloads, bookmarks and copied text can remain after you close a tab.

See the [privacy guide](../PRIVACY.md) for details about websites, Tor, quotes, crash reports, backups and permissions.

## Read, listen, translate and hide

- **Reading view:** on an article, tap the book in the address bar, or **••• → Reader**. You get the text and its pictures, and nothing else. **Text and paper** changes the size, the typeface and the colour of the page.
- **Listen** reads the article aloud with your phone's voice. While it reads, tap a paragraph to go there.
- **Translate:** choose **••• → Translate**, pick a language and tap **Translate**. Google Translate does this, so Google sees the page. Pages that only you can see when you're signed in don't work.
- **More filters:** the folders under **Settings → Shields** can also hide YouTube Shorts, chat bubbles, newsletter pop-ups and more. **Ad & tracker blocking** has lists for the ads of 31 languages and regions, and you can add a list by its address under **Your rules & lists**. A new install starts with chat bubbles, newsletter pop-ups and share buttons hidden, and with the list for your phone's own language and country.

### Hide a part of a page

Open **••• → Hide a part** and tap what bothers you. It gets a red frame. Tap **Hide**, and it stays off this site.

<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="images/how-hide-compact.webp">
    <img src="images/how-hide.webp" width="100%" alt="Hide a part in three steps. 1: on a page, open the ••• menu and tap Hide a part. 2: tap what bothers you, such as a pop-up, then tap Hide; + and − pick more or less. 3: it’s gone and stays off this site; tap Done. Want it back? Tap the shield, then Hidden by you here.">
  </picture>
</p>

- **More or less:** if the frame is around only a piece of it, tap **+**. **−** goes back. When a page has several that look the same, tap **All** to take them together.
- **Look first:** the eye shows the page without it, before you decide.
- **From the page itself:** hold a link or a picture and choose **Hide on this site**.
- **Bar in the way?** Drag it up or down.
- **Bring it back:** tap the arrow on the bar right away, or later the shield and then **Hidden by you here**.

Shields must be on for the site. In a private tab it's hidden only until the page loads again.

## Downloads

Cookies saves files to **Downloads → Cookies** on your phone. Only save media you have permission to keep.

- **Later:** when Cookies asks about a file, choose **On Wi-Fi**, **In an hour** or a time.
- **Only on Wi-Fi** and **Speed limit** are under **Settings → Downloads**.
- **Without a connection** a download waits and goes on by itself when there's one again.
- **Several links at once:** paste them together into **Download from a link**. `https://example.com/part[01-12].zip` stands for twelve files.

### Grabber

Open **••• → Grabber** on a page to find videos, pictures, audio and files. If a video loads only when it plays, start it and tap **Scan again**.

<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="images/how-grabber-compact.webp">
    <img src="images/how-grabber.webp" width="100%" alt="Grabber in three steps. 1: on a page, open the ••• menu and tap Grabber. 2: tap the video, picture, song or file you want, or tap the circles for several. 3: choose a quality and tap Download.">
  </picture>
</p>

1. **Tap what you want.** Each video, picture, song and document appears once, even when the page shows the same photo in several sizes, crops or background colours. A tap lists its versions with their file sizes. The best one is already chosen, so you can tap **Download** right away. A picture marked **Full size** has an original on another site, which is only contacted when you open or download it.
2. **Or select several.** Tap the circle on each item, or **Select best** to mark the few that stand out. Tap **−** or **+** for fewer or more. Then tap **Download** at the bottom. Each item is saved in its best quality unless you picked another.
3. **Narrow the list.** Search by name, site, format or quality such as **1080p**. **Filter and sort** narrows it by size, shape, colour, format and type, and changes the order. Each choice shows how many results it leaves. Press and hold an item to preview it.

Grabber reads each stream's playlist to find its qualities, and joins picture and sound on your phone when the site sends them separately. Sites that hide which files belong together can still show something twice. Copy-protected videos can't be saved.

<details>
<summary>See Grabber with two videos selected</summary>

<p align="center">
  <img src="images/screens/grabber.png" width="290" alt="Grabber showing two selected videos and their quality options in a simulated Android test">
</p>

</details>

### Download from a link

Open **••• → Download from a link** and tap **Paste**. Cookies reads the link and shows its title, picture and sizes.

<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="images/how-link-compact.webp">
    <img src="images/how-link.webp" width="100%" alt="Download from a link in three steps. 1: open the ••• menu and tap Download from a link. 2: copy your link first, then tap Paste. 3: choose Video or Audio and a quality, then tap Start Downloading.">
  </picture>
</p>

- **Video:** choose **Best available** or a resolution from 360p to 4K.
- **Audio:** choose MP3 with a bitrate, M4A, Opus or WAV.
- **Advanced options** has 60 FPS, playlists or part of one, subtitles, the cover picture, trimming, cutting out sponsor segments and network headers.
- Check the line under **Download readout**, then tap **Start Downloading**. Your quality choice is kept for next time.

A link straight to a photo, PDF, archive or other file shows **Download file** instead. For the files on a page, tap **Find files** or **See files**. Filter by **Photos**, **GIFs**, **PDFs** or another type and tap the file you want.

For items that appear after scrolling or playing, open the page in Cookies and use [Grabber](#grabber). Downloads go to **Downloads → Cookies**. Trimming is off while Tor is on.

### Keep the video engine up to date

yt-dlp is the part of Cookies that reads YouTube and other video pages. When a site changes, downloads from it can stop until yt-dlp is repaired. You can get a repaired version without a new Cookies.

1. Open **Settings → Downloads → Video engine** and tap **Check**.
2. If a newer version is out, tap **Update**. It's about 3 MB.

When a link or download fails in a way that a newer version may solve, the same offer appears below it. If the regular version is already the newest, Cookies also looks for an early one.

Cookies checks the signature of yt-dlp's makers and starts the new engine once before using it. **Go back to the built-in engine** returns to the one that came with Cookies. A newer engine can't solve private or copy-protected videos, or a site that takes your connection for a bot.

### WhatsApp Status downloads

1. View the photo or video in WhatsApp first. Cookies can only show statuses that are still on your phone.
2. In Cookies, open **••• → Download from a link → WhatsApp Status**. The first time, select WhatsApp’s `.Statuses` folder and allow access.
3. Select the photos and videos you want and tap **Save**, or tap **Save all**.

## Quick reference

| To do this | Where to tap |
| --- | --- |
| Copy a link without common campaign tags | Open the menu or hold a link and choose **Copy clean link** when offered. The original copy option stays available. |
| Tune blocking for a site | Tap the shield in the address bar. |
| Open an isolated tab | Choose **New private tab** on supported WebView versions. |
| Pause or resume a file | Choose **Downloads**. The server must support resuming. |
| Group related pages | In the tab switcher, hold a tab, drag it onto another and release when it lights up. |
| Choose a search engine | Open **Settings → Search → Search engine**. You can turn suggestions off under **Search**. |
| Search somewhere else just once | Type, then tap an icon above the keyboard. YouTube is there from the start, and the gear next to it adds Brave, Google, DuckDuckGo and others. Your usual search engine stays as it is. |
| Play media outside the browser | Start a video or song, then [switch apps or turn off the screen](#background-play). |
| Go to the next tab | Slide along the address bar. |
| Bring back a closed tab | Hold **Tabs** and choose **Closed tabs**. |
| Put a page on your home screen | Choose **••• → Add to phone**. |
| See who was blocked | Tap the shield, then **Who was blocked**. |
| Play without the internet | On the "You're offline" page, tap **Play while you wait** ([how to play](#play-without-the-internet)). |
| Keep many tabs open | Nothing to do. Pages you haven't looked at for a while go to sleep to save memory and load again when you go to them. |
| Get to History, Downloads, a new tab and more | Hold **Home**, **Bookmarks**, **Search** or **Tabs** at the bottom. |
| Upload several files | In the file list, hold the first file, tap the others and then **Select**. The upload goes on in another tab, in another app and with the screen off. Some phones stop apps in the background to save battery. |
| Sign in with a passkey | Choose the passkey on the website. If it isn't offered, check **Settings → Accounts & passwords → Passkeys**. Your password manager has to accept Cookies as a browser. |
| Watch a YouTube video on its own | On a video's page, slide the video down. Slide it up or go back to return to the page. |
| Protect important sites | Nothing to do. Banks, payment, tax and password sites always get extra protection, and an address that imitates one is stopped with a warning. To protect another site too, tap the shield and turn on **Extra protection**. |
| Mix an accent or background | In **Settings → Customize → Colours**, tap **Accent colour** or **Background colour**. |
| Restore a colour | Open its mixer, tap **Default** and then **Apply**. |
| Back up bookmarks | Open **Settings → Library & backup → Export settings & bookmarks**. Keep the file private. |
| Change the layout | Open **Customize** to move the address bar or choose System, Light, Dark or Night. A new install follows the phone's light or dark mode. |

### Background play

Start a video or song with sound, then switch apps or turn off the screen. Use the media controls to pause or resume. Some sites and phones limit background playback.

### Play without the internet

![Cookie Roll: a cookie jumps over a mug while raptors, a stegosaurus, T. rex, a bird and a pterodactyl come towards it](images/cookie-roll.webp)

When a page can't load because you're offline, tap **Play while you wait**. Your cookie, the one from your app icon, rolls along and you help it past what's in the way. The game is in black and white and needs no internet.

- **Tap** to jump. **Hold** for a higher jump.
- **Birds** and the pterodactyl come low, high or diving. Jump over the low ones and stay down under the high ones.
- **Dinosaurs** run towards you: raptors alone and in pairs, a stegosaurus and T. rex.
- **A bird right above a mug or the butter** leaves room for a short tap only.
- **Chocolate chips** give extra points. **Icing** saves you once when you bump into something.

It gets faster the further you roll, and your best score is kept. When you're back online, tap **Back online. Open page**.

### Choose your Cookies icon

![The Cookies app icons](images/icons-compact.webp)

Open **Settings → Customize** and tap the **App icon** folder. The 81 icons are sorted into groups such as Treats, Flavours, Moods, Gems, Festivals and Characters.

The icon you choose gives the whole app its look: the buttons and switches, the pages and cards, the glass bars, the tiles in Settings and a home page of its own. **Sky**, the logo, has the sun and clouds by day, and stars with a cookie for a moon at night. Halloween brings bats and an orange moon, Ocean brings waves, Donut brings sprinkles. Every look works with Light, Dark and Night. **Golden**, the first one, keeps the app's plain colours.

The browser changes immediately. Some launchers take a moment to refresh.

If you had mixed your own colours, they make way for the new look. Tap **Keep my colours** in the message to have them back. You can also mix new ones on top of a look under **Customize → Colours**, and **Default** in the mixer brings back the look's own colour. A home page photo stays where it is and covers the look's home page.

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

Cookies gets the photo of a Google account from Google by itself, a moment after you sign in. On the account pages of other services, it can use the picture labelled with the same email you saved. To get a photo again, tap the account's picture, open the account details and select **Sync profile photo**. If a site keeps its picture private, choose one from your gallery. **Use initials instead** stops automatic photo updates for that account.

### Public Instagram pages

With **Hide cookie notices & pop-ups** on under **Settings → Shields → Pop-up & banner blocking**, Cookies can hide the floating sign-up banner over visible Instagram posts. Private profiles, login screens and server limits still apply.

### Mix your own colours

In **Customize**, choose the background or accent. Pick a hue on the rainbow, then move across the gradient for intensity and up or down for brightness. Or enter a six-digit hex code such as #7550D8. Check the live preview and tap **Apply**. **Cancel** keeps the old colour.

System, Light and Dark share your mixed background. Night starts black and keeps a separate background if you choose one there. Tap **Default → Apply** to follow the theme again. A home photo stays in place. Picking a new accent turns off automatic photo matching.

<details>
<summary>See Customize and the gradient mixer</summary>

<p align="center">
  <img src="images/screens/customize.png" width="290" alt="Customize with the colour mixer and app icons">
  <img src="images/screens/colour-mixer.png" width="290" alt="Live preview, colour gradient, rainbow hue control and hex input">
</p>

Screens from an Android emulator and simulated tests. [View the Settings folders](images/screens/settings.png).

</details>

## Updating inside the app

From 1.30.0 on, Cookies updates itself. On an older version, [move your data first](MIGRATION.md).

Cookies shows an **Update available** pop-up with the version and file size when it finds a newer stable release. You can stay in your current tab.

- Tap **Update** to download from GitHub. Cookies checks the size, SHA-256 checksum, app ID, version and signing certificate. Tap **Install** and confirm with Android.
- Tap **Later** to pause reminders for that version for 24 hours. A different release can still appear. You can always check manually under **Settings → About Cookies → Check for updates**.

**Automatic update alerts** start on in the GitHub build and respect your saved choice. Cookies checks when you open or return to the app and about once a minute during normal browsing. Quick app switches share a check. The pop-up waits while you type, use a menu or play media.

Automatic checks pause when Cookies is closed, in private tabs or while Tor is on. Network problems or GitHub request limits can delay alerts. Turn them off in **Settings → About Cookies**. [How update checks work](../PRIVACY.md)

## What to expect

Cookies uses Android System WebView. Keep Android and WebView up to date. Some websites limit sign-in, media downloads or background playback. Filtering and private tabs cannot guarantee safety or anonymity.

[Report a bug](https://github.com/Bhasmaasur/Cookies/issues/new?template=bug.yml) with your Cookies, Android and WebView versions. Leave out personal details. For sensitive concerns, follow the [security reporting guide](../SECURITY.md).

## Project links

[Android build](BUILD.md) · [F-Droid](FDROID.md) · [Testing](TESTING.md) · [Changelog](../CHANGELOG.md) · [Verification](RELEASE.md#verification)

Cookies uses Kotlin, Jetpack Compose and Android System WebView. The [2.5.1 build](https://github.com/Bhasmaasur/Cookies/actions/runs/53104806618) passed 626 automated Android tests. The F-Droid test ran separately.

[Original pencil sketch of Bhasmaasur and Cookies](images/sketch.webp)

## License

Copyright © 2026 Bhasmaasur

Cookies is free software. You can use, study, share and change it under the [GNU General Public License, version 3](../LICENSE) (`GPL-3.0-only`). It comes with no warranty.

Bundled components, filter lists, fonts and search engine logos keep their own terms. One filter list, Peter Lowe’s, doesn’t allow commercial use. See the [third-party notices](../licenses/THIRD_PARTY.md).
