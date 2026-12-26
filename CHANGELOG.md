# Cookies changelog

Versions before 1.30.0 can no longer be downloaded. Their notes stay here as a record.

## 2.1.0

- **Your app icon now changes the look of the whole app.** Pick one, and the buttons, pages, cards, glass bars, menus and Settings take on its colours. The home page gets a drawing of its own: waves for Ocean, sprinkles for Donut, bats for Halloween, lanterns for Eid, a sky of stars for Moon. All of it works with Light, Dark and Night. **Golden** keeps the plain colours you know.
- **36 new icons, 80 in all.** New are the Treats (Donut, Macaron, Waffle, Rainbow and more), Gems (Emerald, Ruby, Sapphire, Amethyst, Opal), and icons such as Galaxy, Moon, Kitty, Gingerbread, Halloween, Eid, Easter, Lotus and Sunflower. You'll find them under **Customize → App icon**.
- **If you use another icon than Golden,** the app takes on its look with this update. Colours you mixed yourself stay until you choose another icon, and the message that follows lets you keep them even then.
- The screen you see while Cookies starts has the colour of your look too (Android 13 and later).

## 2.0.1

**A new look for the whole app.** Every screen is redrawn, with one set of buttons, lists and colours.

- **Liquid glass.** The address bar, menu, tab buttons and sheets are clear glass that bends the light behind them. Over a website they take on the colours of the page. Below Android 13 the glass is simpler, and you can turn it off under **Customize → Look and feel**.
- **A new logo:** a golden cookie with a bite out of it.
- **44 app icons.** 26 are new, such as Midnight, Strawberry, Mint, Aurora, Gold and Heart. They sit in the **App icon** folder on Customize, and the 18 you had are all there. The first black and white icon is now called **Original**.
- **The address bar is at the top, with five buttons at the bottom:** Home, Bookmarks, Search, Tabs and Menu. This is the **Split** layout. If you chose it or another one before, that stays. Change it under **Customize → Address bar**.
- **The home page** has your cookie, with a soft glow, over one search field.
- **Tabs** are larger cards with the page's name below. Search your tabs at the top of the list.
- **Settings** are grouped in cards with an icon for every row. Titles shrink into the bar as you scroll.
- **The address bar stays apart from the page.** Websites are never covered by it, so nothing at the end of a page is out of reach.
- New icons and a new typeface throughout. The book-style headings are still there under **Customize → Serif headings**.
- The first accent colour is now caramel. A colour you picked yourself stays.
- **Brave Search** is the search engine Cookies starts with. If you picked another one, it stays. Change it under **Settings → Search**.
- **Faster downloads from the start:** five files at a time, with up to 32 connections for a big one. If you set your own numbers, they stay. Cookies now uses fewer by itself for small files, and when a server hangs up on some of them or refuses them. Before, that could end the download.

## 1.31.0

- **Grabber combines duplicates by looking at the pictures.** The same photo in another size, crop or format, with a watermark or on another background is one tile, and tapping it shows every version. Videos count as the same when a frame and their length match. The comparing happens on your phone. Turn it off with **Filter and sort → Combine duplicates**.
- **Full-size originals.** Search pages show small copies of pictures. Grabber finds the original behind them and offers it first. Many shops link a shrunken copy as the original (370 × 520, say); Grabber asks for the picture as it was uploaded (1715 × 2410). If its site doesn't hand it out, or it turns out smaller, you get the best version there is.
- **Select best** picks the few that stand out instead of everything: the largest, sharpest pictures and the highest-resolution videos, without banners and icons. Use **−** and **+** for fewer or more.
- **Filter and sort** is new. Filter by size, shape, colour, format and type, with the number of results on every choice. Sort by best, resolution, file size, page order or name, either way round. Show two, three or four pictures in a row.
- **The address bar no longer lists your past searches and visited sites.** To get them back, turn on **Settings → Search → Show history in search**. Pictures you preview from Grabber stay out of your history.
- A picture whose address says JPG or PNG is saved as JPG or PNG, not as the WEBP or AVIF some shops send instead.
- **Protection is always on.** Banks, payment, tax and password sites always open encrypted only, can't be captured in screenshots and keep only their address in your history. An address that imitates one is always stopped with a warning. The switches for this are gone, and earlier choices to turn it off no longer count. Cookies also asks for your fingerprint or screen lock before it fills any saved password, unless you turn that off under **Passwords**.
- The **Download file?** window for apps no longer has the long warning about fake banking apps. Cookies still always asks before it downloads an app.
- **Customize** keeps all app icons in one folder, sorted into groups.
- Ticks, selected chips and main buttons in Grabber stay visible with a very light or very dark accent colour. Sizes that aren't complete yet say **At least**.

## 1.30.0

**This version has a new signing key, because the old one was lost.** Android can't install it over 1.29.0 or older. Before you remove the old app, [save your bookmarks, settings and passwords](docs/MIGRATION.md#from-129-or-older).

- **Grabber shows each video, picture and file once.** Tap it to choose the quality, size or format. The best one is already chosen, so **Download** is enough. Streams are read to find every quality, and their pieces no longer show up as files.
- **Download from a link** has a new screen. Choose video or audio, a resolution from 360p to 4K or a sound format, then **Add to queue**. The link is read as soon as you paste it, and each quality shows its size.
- **Advanced options** include 60 FPS, playlists and ranges, subtitles, cover pictures, trimming, SponsorBlock and network headers.
- Streams that send picture and sound separately are saved with sound. They used to come out silent. DASH streams can now be saved from Grabber.
- Upright videos count by their short side, so choosing 1080p for a Short or a Reel gives you 1080 × 1920.

Security fixes:

- Web pages can no longer save files to your phone without asking. This includes apps hidden inside a link.
- Cookies stay with the site they belong to when Grabber follows a redirect. Grabber uses a private tab's own cookies in private tabs.
- File names that hide their real ending with invisible characters are shown as they are.
- Another app acting as a file picker can't make a website upload Cookies' own files, such as saved passwords.
- Links on pages can only open screens other apps offer to the web, and never Cookies' own files.
- A saved password is no longer filled into a sign-in box that belongs to another site's picture or frame.
- Android 10 no longer lets another app place a fake screen in Cookies' spot in recent apps. Cookies' own updates, filter lists and quotes refuse unencrypted connections.

## 1.29.0

- **Customize → Layout → Split** puts the address bar at the top and Home, Bookmarks, Search, Tabs and Menu at the bottom. Existing layouts stay as they are.
- **Download from a link** looks for original GIFs in page data and in the matching open tab. It checks GIF bytes even when the host reports a video.
- **Save as GIF** turns supported X animations and short clips into silent loops on the phone. Conversion is limited to 30 seconds at 12 frames per second and a 480-pixel long edge. Original GIF downloads keep their original quality.
- Four new icons bring the collection to 18. Try Bhasmaasur, Crescent, Inferno and Grove.

## 1.28.0

- **Download from a link** shows files as soon as the page scan finishes. Switch to **Video & audio** for player options.
- Filter results by type, including photos, GIFs, PDFs, other documents and archives. Tap a file or download the visible group of images.
- Cookies recognises more direct file types, download buttons, embedded PDFs and image links without extensions. Downloads keep the original file bytes and use the server’s suggested name where available.

## 1.27.0

- Grabber groups repeated links and identical image previews. Search by name, format, quality or site. Sort results, review selected items and preview versions. **Select best** chooses one recommended version per visible result. Downloading remains a separate step.
- The GitHub build checks for stable updates when you open or return to Cookies and about every minute during normal browsing. The prompt waits for a clear screen. Automatic checks skip private tabs and Tor.
- Nine new app icons bring the total to 14. Try Holi, Diwali, Glacier, Lava, Sakura, Pirate, Ghost, Honey or Neon in **Customize → App icon**.
- A shorter About page keeps credits under **Licences**. Downloads now shows only controls and their hints.

## 1.26.0

- Choose Classic, Christmas, New Year, Orbit or Matcha in **Customize → App icon**. The launcher and the browser use the same design.
- Home rotates Sanskrit passages with English meanings, short lessons and quotes. The new readings are bundled for offline use.
- Night starts black even if System has a custom background. You can set a separate Night background.
- Accounts can pick up a matching profile picture on supported provider pages. Choose **Sync profile photo** to retry, or use initials or your own picture.
- Shields can hide the floating sign-up banner on public Instagram posts and profiles. Instagram still controls what needs a login.

- Cookies is now licensed under the GNU GPL, version 3. The license texts of bundled components are included.
- Builds made for F-Droid ask before checking GitHub for updates, and daily checks start off there. The version from GitHub works as before.
- The bundled yt-dlp can be built from source with `tools/build-ytdlp.sh`.

## 1.25.0

- Cookies shows a small **Update available** pop-up for new stable versions, even when you return to a regular tab. Tap **Update** to download, then **Install** after verification. Android asks for confirmation.
- **Later** pauses reminders about that version for 24 hours. Manual checks in **Settings → About Cookies** remain available.
- Daily checks start on unless you previously saved a preference. They contact GitHub while Cookies is open and skip private tabs and Tor. Turn them off in **Settings → About Cookies**.

## 1.24.0

- Customize now has a gradient mixer for background and accent colours. Drag the hue and shade controls or enter a six-digit hex code. Preview your choice before applying it.
- Previously saved colours still work. A custom background keeps its exact colour across themes. Tap Default and Apply to follow the theme again.
- Text and foreground icons adjust for contrast. The mixer also supports screen reader adjustments and keyboard input.

## 1.23.0

- Settings opens to nine folders. Tap a category to see its controls and use Back to return to the list.
- Open Settings → Customize → Background colour to pick one of nine colours or reset to Default. The background follows light, dark and night themes independently of the accent. Home photos stay in place.
- The first stable app has a new Android ID and signing certificate. Install it alongside the test app and [move your bookmarks and settings](docs/MIGRATION.md). Keep your old copy for saved passwords and sign-ins.

## 1.22.0 (pre-release)

- Quotes, Search suggestions and Connect to sites early start on. Cookies respects any choice you already saved. Suggestions and early connections stay off in private tabs and Tor.
- Choose from 20 accent colours in Customize, including 12 new ones. Each colour has a name and a high-contrast check mark when selected.
- Background playback is automatic on supported sites and phones. The old playback setting is gone. You can still pause and resume from the media controls.
- Tabs, buttons, switches and gestures use the same gentle haptic feedback. Overlapping taps are combined into one.

## 1.21.1 (private test)

- Settings → Security opens directly to Banking and important sites. Removed the device status card and its checks from this screen. Your protection settings stay the same.

## 1.21.0 (private test)

- A new Cookies release certificate and Android application ID allow side-by-side installation with 1.20.0. See the [migration guide](docs/MIGRATION.md).
- In-app updates with an optional daily check, download progress, digest and APK identity checks, and Android confirmation. Release builds no longer use a debug signing key. Media engine updates now come with the app.
- New private sessions receive distinct WebView profiles. The browser stops loading if a private profile cannot be selected. Private address entry omits normal history. Private page thumbnails and private-only groups stay out of saved sessions.
- A separate Copy clean link option, opt-in network suggestions, preloading and quotes, confirmation for normal downloads, and lower default download concurrency.
- History writes are serialized and delayed snapshots are taken after a burst of activity. Clearing history invalidates startup reads and cached suggestions.
- Added a build workflow, owner signing tool, privacy and security documentation, tests and a phone mockup.

## 1.20.0

### Holes closed
- Passwords: every Indian bank's new address ends in ".bank.in", an ending Cookies didn't know as a
  shared one, so all of them counted as one site and a password saved at one was offered at the others.
  2,141 endings added since OkHttp's list was made are now known (from publicsuffix.org).
- A site that didn't answer over HTTPS, or answered with a bad certificate, was opened without
  encryption by itself after 3 seconds. Anyone on the same Wi-Fi could bring that about, then read and
  change the page. Cookies now asks first, and doesn't offer it at all for a bank or for a site that has
  opened encrypted before. A site that's only slow is waited for.
- Every form a page sent was copied into memory, for download buttons that need it: sign-ins, card
  numbers and codes too. Forms with any of those are never copied, and the copy of any other goes
  after two minutes.
- A long address lost its end in the address bar: "paypal.com.account.example" showed as
  "paypal.com.acc…". The start gives way now, and the site's own name stands out.
- Another app could start a download in Cookies, with your cookies, without a question. It's asked now.
- The copy of a site's cookies made for the video downloader stayed in the cache, marked as fit for
  unencrypted connections. It goes when the download is done and only travels encrypted.
- The lock showed on error pages of https addresses. A page over http now says "Not secure".

### Banking and other important sites
On by itself for some 190 banks, payment, investing, tax and password services, addresses that read
like a bank's, and any site you add (tap the shield).
- Encrypted or not at all.
- None of Cookies' own scripts, nor the filter lists', run in the page (only the password manager's);
  trackers are still blocked. Fingerprint guard stays out too, as banks take it for tampering.
- No screenshots, screen recording or picture in the recent apps (can be turned off), and other apps'
  windows can't lie over the page (Android 12 and later; before that, touches through one are dropped).
- History and saved tabs keep only the bank's start page, the tab list no picture of it, the keyboard
  nothing you type.
- Your fingerprint, face or screen lock before a saved password is filled.
- Closing the tab signs you out: session cookies, which WebView keeps even after a restart, are deleted.
- A tick in the address bar when the address is certain to be the real one, never by the look of its name.

### Fake copies and scams
- A warning before an address that imitates a bank's opens: a real address put in front of another,
  look-alike letters, one letter off, the name beside "kyc", "login" and the like, or on a free host.
  Also one that looks like a site you have a password for. The warning leads to the real site. Of
  120,000 popular addresses, 13 get it, most of them named after PayPal.
- 125,000 phishing, scam and malware sites don't open (HaGeZi's Threat Intelligence Feeds, looked up
  on the phone, refreshed daily), also with ad blocking off.
- The password you use at your bank, typed into another site: Cookies tells you.
- Apps (APK) from websites are always asked about, with a word on fake banking apps.

### Also
- Settings > Security: whether the phone is ready for banking (web engine up to date, screen lock, lists).
- Lock Cookies: your fingerprint, face or screen lock when you open it or come back after a minute.
- The site's certificate in the shield's sheet.
- A copied password leaves the clipboard after a minute (or when you're next in Cookies).
- Card, account and phone numbers, email addresses and what looks like a password aren't sent to the
  search engine as you type.
- A box for a password on an unencrypted page gets a warning above the keyboard.

### Tests
- `BankingFlowTest`, `SafeSitesTest`, `banking-test.js`: the attacks above, one by one.

## 1.19.0

### Signing in (ChatGPT, Claude and everywhere else)
- "Continue with Google / Apple / Microsoft" opens in a window over the page, not as a tab. It used to
  open a tab in a new tab group, jump to it, jump back, and leave the group and its bar behind; the
  page that asked was stopped meanwhile. Now that page stays where it is, running, and is there the
  moment the window closes itself. The window's top says whose page it is (always: a copy of Google's
  page shows its own address) and who opened it. Leave it with ×, Back, or by pulling its top down;
  "Open as a tab" turns it into one. Windows without a size, and pages of the site itself, are tabs as
  before. Pop-ups you didn't ask for are blocked as before.
- Adding an account in Cookies opens the same way, over the screen you're on, and closes by itself once
  you've signed in.
- Going to your mail for the code no longer costs you the page: for ten minutes after you leave Cookies,
  the page you're on is kept as firmly as the app itself. Android used to stop it first to free memory,
  and it loaded from the start when you came back, the code box and what you had typed gone.
- "Save password?" and "Add this account?" wait until the page has finished signing you in, and come one
  after the other. They came up together, over a page still loading.
- A sign-in window on a slow connection has 15 seconds to answer (it was given up on after 4).
- Closing a sign-in window half way is no longer taken for having signed in.
- The steps of a sign-in stay out of History: opening one again only fails.

### Pages hold still
- The keyboard: a page makes room for it once. It was laid out again at every step of the keyboard's
  way up and down (16 times in a quarter of a second), which made chats, with their box at the bottom,
  tremble.
- The address bar sliding away or back: the same, once instead of 11 times.
- The loading line runs once through a sign-in's redirects instead of starting over at each.
- A new page shows the app's own colour until it has drawn something, not a white flash.

### Checked less
- ChatGPT, Claude, Perplexity, Grok and other assistants, and sign-in pages, find every browser function
  untouched, as Reddit does since 1.16.4: they check the browser over and over, and what Fingerprint
  guard changes there earns "Verify you are human" and being signed out. Ads and trackers are still
  blocked there.

### Tests
- `SignInWindowFlowTest`: the window from opening to closing, Back, pulling it away, turning it into a
  tab, windows of its own, other tabs meanwhile, your address offered in it, the questions afterwards;
  and the page's size, frame by frame, as the keyboard and the address bar move.
- `SignInTest`: what claude.ai, chatgpt.com and auth.openai.com load to sign you in, against every list.
- `checking-sites-test.js`: the assistants and sign-in pages.

## 1.18.0

### Search, like YouTube's
- The box opens where your toolbar is (it was always at the bottom), with ← to leave, × to empty it
  and a microphone while it's empty (not in private tabs or on Tor; hidden when the phone has no voice
  service).
- Nothing typed yet: your latest searches, then sites you were on. Tap one to search again; touch and
  hold to forget it. They're read from the results pages in your history, whichever engine they were
  with, so clearing history clears them and private tabs never add to them.
- Typing: up to ten suggestions, from the first letter (it took two), the best one next to the box,
  with what you haven't typed yet in bold. Searches of yours that fit come first. A space counts:
  "explain " asks for the next word.
- ↖ on every line puts it in the box to go on from.
- The list no longer blinks or shuffles between letters: the last suggestions stay until the next ones
  are there, and deleting a letter brings its list back at once. The connection to the engine's
  suggestions opens with the box, so the first ones come sooner.
- "Search with …" shows only when there's nothing better, such as with suggestions off.
- Scrolling the list puts the keyboard away.

### Fixes
- Settings, and every other list, when flicked up and down fast (since 1.17.0): bouncing off an end
  swings a touch past rest, and a flick the other way just then froze the page there, slightly
  stretched, and was lost. Now a bounce never holds up scrolling. The bounce itself is about a
  quarter of what it was, starts without the short stop at the end, and the page is stretched as a
  picture instead of having its text drawn again at every step, which made it tremble.

### Tests
- `SettingsScrollTest`: the real Settings, flicked back at eight moments of the bounce, frame by frame
  (fails on 1.17.0). `AddressSearchTest`: what's listed and in which order, arrows, holding, both
  toolbars, every engine's results pages. 250 unit tests, all passing.

## 1.17.0

### The ⋮ menu in one movement, as in Chrome
- Put a finger on ⋮ and slide, or just hold it: the menu opens under your finger. The item you're over
  lights up (the light glides from item to item, the icon swells a little, the phone ticks), lines and
  greyed-out items don't. Let go on an item and it's done; let go outside and the menu closes; let go
  on something greyed out, or without having moved, and it stays open to tap in. A tap works as before.
- Works from a toolbar at the top or the bottom. Slide past the menu's far end and it stretches after you.
- The menu shows all its items at once when they fit; it used to stop at 640 dp, which hid Settings on
  most phones. On a small screen it moves along when your finger nears its end.

### Elastic everywhere
- Pull anything past its end and it stretches like rubber, held at that edge, harder the further you
  go; let go and it springs back. A fling that hits the end bounces off it. The home page, Settings,
  Customize, History, Bookmarks, Downloads, Passwords, the Grabber, tabs, the group bar, suggestions,
  the menu, sheets, dialogs and rows of chips.
- Android's own stretch, used until now, needs Android 12 and more on the page than fits: the home
  page, short lists and empty screens didn't move at all.
- Pulling a sheet down still closes it. Off with Customize → Reduce motion.

### Tests
- `ElasticTest`: both ends, going back, short pages and empty screens, sideways rows, a fling, sheets,
  Reduce motion. `MenuDragFlowTest`, with a finger on the real app: slide and pick, let go outside, on
  something greyed out, holding, a tap, the toolbar at the bottom, a small screen, the home page
  stretching. 240 unit tests, all passing.

## 1.16.5

- Reddit is no longer a search engine in Cookies: it kept blocking searches from people who aren't
  signed in. If it was yours, you now search with DuckDuckGo. Reddit's site opens as before.
- 225 unit tests, all passing.

## 1.16.4

### Reddit: "You've been blocked by network security"
- Reddit checks the browser before it lets a signed-out visitor in. It doesn't say what it looks for;
  these are the things about Cookies that such a check could object to, with Shields on or off:
  - It said it was Chrome in a form no browser uses: WebView's own user agent, with the phone's model,
    build and exact version, minus the "wv". Now it's the short one Chrome, Brave and every other
    Chromium browser send, on every site. That also stops telling sites which phone you have.
  - Its page script replaced `form.submit()` (what Reddit's check ends with) in a way the page could
    see, and wrapped other functions. The replacement now reads as the browser's own, like the rest;
    and on Reddit and in captcha frames (hCaptcha, reCAPTCHA, Cloudflare) nothing is replaced at all.
  - With Shields off for a site, the Global Privacy Control header was still sent. Now it isn't.
- If Reddit still refuses, Cookies deletes what Reddit stored about the signed-out visit and opens the
  page once more. After that, a search offers "Search with DuckDuckGo" (or your other engine) for the
  same words on Reddit; other Reddit pages stay as they are, with a line on the likely reason.
  Signed in to Reddit, your cookies are never touched.

### Fixes
- Recents: Cookies now hands Android its name and picture itself, so its own icon shows instead of
  the Android stand-in that some Recents screens fell back to.
- Brave Search's "Get Brave Browser" box is hidden (with Shields on).
- Clearing history and browsing data have a bin for an icon instead of a brush.
- `video.play()` had lost its name to pages that looked, on every site.

### Tests
- `checking-sites-test.js` (10): on Reddit and captcha pages every property of the window and of every
  built-in is the same before and after Cookies' script; elsewhere each wrapped one reads exactly as
  the original (this found `submit` and `play`); Brave's box goes, results, menus and suggestions stay.
- `RedditFlowTest` through the real app: refused, tried once more, then the other way to search; signed
  in keeps its cookies; the picture handed to Recents. 224 unit tests, all passing.

## 1.16.3

### Sites that ask you to turn off your ad blocker
- **A wall laid over the page is closed**, with what it leaves behind: the dark backdrop, a page that
  no longer scrolls, blurred text. Recognised by what it says, in more than 15 languages; cookie, sign-in,
  newsletter and subscription boxes are left alone, and so are menus and articles about ad blockers.
- **From then on the site doesn't notice.** Sites find an ad blocker by seeing their ads fail to load
  or their test elements vanish. For a site that has shown a wall, blocked requests now get an answer
  that looks right (AdSense, Google Ad Manager, Google's video-ad player, Amazon, "ads.js" bait files
  and others each have a stand-in that does nothing), its test elements aren't hidden, and the common
  detectors are told there's no ad blocker. Nothing is loaded from the ad network. If the wall keeps
  coming back, or it is the whole page, the page opens once more that way by itself.
- Sites that check on their own servers can't be opened with ads blocked: those get an "Allow ads
  here" button in the message.
- Everywhere else a blocked request still fails as before, so ad-block tests still score.
- **Rules that were being skipped now run.** The filter lists already know thousands of these sites,
  but Cookies didn't have some of the scriptlets they use, nor uBO's stand-ins for Google's video ads
  and others; and a few it had were only known under their short names (`prevent-fetch` and
  `set-constant` written out were ignored). 98% of the scriptlet rules now run, apart from those
  that press buttons in cookie notices.
- Settings > Shields > "Get past ad-blocker walls" (on), and in a site's Shields panel "Hide the ad
  blocker from this site". The list of such sites is cleared with browsing data, isn't in backups, and
  isn't kept for private tabs.
- Turning Shields off for a site now also stops its site-specific scripts on the reload; the ones from
  before stayed until the tab was closed.

### Tab groups: a bar at the bottom
- While you're in a group its tabs are a row of round site icons at the bottom of the screen, whichever
  toolbar layout you use: tap one to switch, × on the open one closes it, + adds a tab to the group, ^
  opens the group in the tab switcher. It slides away with the toolbar as you scroll and while you type.
- Closing a tab in a group stays in the group, and Undo puts it back in its place there.

### Fixes
- Grabber: touch and hold plays or shows the item as before, and Back now returns to the Grabber as you
  left it (your picks, formats and place in the list) instead of a new tab.
- Accounts is no longer in the ⋮ menu; it's in Settings and on the home page.
- A tab playing in the background really keeps playing when you switch to another tab with Background
  play on: 1.16.2 said so, but switching still paused its page.

### Tests
- `AdWallTest`: what blocked requests answer on ordinary sites and on ones that check, every stand-in
  the lists name exists, 97%+ of their scriptlets run. `adwall-test.js` (54), run against the shipped
  script: walls in 14 wordings and languages closed, repeated ones counted, a page that is only a wall
  reported, 12 kinds of other boxes and pages left alone, common detectors and Google's video-ad player run.
- `GroupBarFlowTest`, through the real app: the bar in all four toolbar layouts, switching, closing,
  Undo, +, ^; Back from a Grabber preview; the menu; a wall remembered, one reload, "Allow ads here". 218 unit tests, all passing.

## 1.16.2

### Background play works when you leave the app
- In 1.16.0 and 1.16.1 the video froze and went silent the moment you left Cookies, locked the
  phone or the floating window opened, though the notification still said it was playing. Cookies
  only told the page's own script it was still on screen; WebView's engine, told that the app's
  window had gone, suspended the video by itself. Now, while a page plays with sound and Background
  play is on, WebView keeps being told its window is there (the usual way WebView apps keep media
  playing), and its page process is kept as important as the app. Paused, it stays that way for five
  minutes, so Play from the notification or the lock screen works; then the page rests as before.
- **The floating window no longer shrinks the page** to the window's size, which made YouTube lay
  its player out again for a page a few centimetres wide. The page keeps its size, and the window
  zooms onto the video, everything around it cut away. If the video was scrolled out of sight, the
  page brings it back into view first. Back to full size, nothing on the page has moved.
- A tab playing in the background (you switched tabs) keeps playing when you leave the app too.

### The old name is gone
- Android's Recents showed the app under its old name with a blank icon: the launcher
  entry still used the old name, kept so home-screen icons would survive the rename. It's now plain
  Cookies, with its own icon, in the launcher and in Recents. After this update the launcher may drop
  the old home-screen icon once; add Cookies again from the app drawer (tabs, settings and
  everything else stay).
- The rest of the old name is gone too: the move from the pre-1.12 settings file and the import of
  backups made before 1.12. Only blocklist entries for other people's sites with those letters in
  their names remain.

### Tests
- `NoOldNameTest`: the app's code, resources and manifest never use the old name.
- `BackgroundPlayFlowTest` through the real app: a playing page keeps its window when you leave,
  stays kept while paused and is let go after five minutes, comes back on with Play from the
  notification; nothing kept for a muted video, with Background play off or after leaving the page;
  the floating window keeps the page's size, learns where the video is and zooms onto it, and puts
  everything back. `media-test.js` (33): the page reports where its video is (the biggest player
  when it plays in a frame, scrolled into view first) without changing anything on the page.
  `SettingsMigrationTest` went with the migration it tested. 206 unit tests, all passing.

## 1.16.1

### YouTube videos play again
- In 1.16.0 a video (on YouTube and elsewhere) played for a moment after each tap on Play, then
  paused itself. The new media notification asked Android for control of the sound (audio focus)
  as soon as a video started, but WebView's own player already holds it while a page plays. Two
  requests from the same app took it from each other: WebView paused the video, and the next tap
  made Cookies pause the page. Cookies no longer asks for audio focus; WebView's player keeps it,
  and it already gives way to calls and other apps by itself.
- Background play, the notification, the lock-screen controls and the floating window work as before.

### Tests
- `MediaServiceTest`: with a page playing, the notification's service never takes audio focus,
  pauses nothing, and its buttons still reach the page. It fails on 1.16.0. 204 unit tests, all passing.

## 1.16.0

### Background play: videos and music keep playing when you leave
- **Settings → Media → Background play**, with three choices: **Video and audio** (the default):
  leave Cookies with a video playing and it goes on in a small **floating window** over your other
  apps (picture in picture), with play/pause and 10 seconds back and forward; with the screen off
  the sound plays on. **Audio only**: the sound keeps playing when you leave or lock the phone,
  without the picture. **Off**: as before.
- Works on YouTube and on other sites' video and audio: while something plays with sound, the page
  is kept "in sight", so it doesn't pause itself when you leave. Muted previews and ads don't count.
- **A media notification and lock-screen controls** while something plays: the site's title and
  picture, play/pause, 10 s back and forward, previous/next where the site has them, seeking, and
  headset buttons. Tapping it opens the tab that's playing. Calls and other apps' sound pause it
  (and it carries on after a call), unplugging headphones pauses it, and after a few minutes paused
  the notification goes away. Closing the floating window stops the video, as in Chrome.

### YouTube (and other web apps) no longer lose your place on Back
- Web apps like YouTube, Instagram and X don't load a new page when you open a video: they draw the
  next screen themselves, and on Back they draw the list again, often at the top, sometimes after a
  reload. Cookies now remembers where you were on each of their screens, from the spot where you
  tapped, and takes you back there on Back (and Forward) once the list has loaded again, unless you
  scroll first or the site puts you back itself.
- Pages you leave stay ready for Back for an hour instead of Chrome's 10 minutes, so coming back
  after watching a long video doesn't load the list again. When a page does have to load again,
  sites that manage their own scrolling (YouTube) are also taken back to your place.

### A bookmark star in the address bar
- One tap on the star bookmarks the page (it fills with a little pop and a haptic tick); another tap
  removes it, with Undo. Touch and hold to rename the bookmark or change its address. "Bookmarked"
  offers Edit right away.

### The Grabber: one entry per thing, with its formats in one list
- The same picture in several sizes and formats (srcset, `<picture>`, a CDN's `?w=…&format=…`,
  WordPress's `-300x200`, Cloudinary, Google's `=s1600`, X's `name=small`, Wikimedia thumbnails),
  the same video as MP4 and WebM or in 360p/720p/1080p, and a stream's playlist for each quality
  now show as **one entry**, the best copy first. A badge ("3 sizes", "2 formats", "4 qualities")
  opens the list of copies, with what tells them apart (1920×1080 · JPG, 720p · MP4, Every quality ·
  HLS) and their size; the one you pick is what downloads. Sections stay: Videos, Audio, Pictures,
  Files, with filters.
- Different photos are never merged: a camera's IMG_1234 and IMG_1235, or two albums' cover.jpg.

### The Grabber finds the source of media that plays
- Players that hide their file (no file name in the address, `blob:` streams, players inside shadow
  DOM or frames) are covered: whatever plays is reported with the file it plays from, and what the
  page fetches is recognised **by what the server says it is**, not by its address: HLS playlists
  (`application/vnd.apple.mpegurl`, or a text that starts with `#EXTM3U`), **DASH playlists**
  (`application/dash+xml`, `.mpd`), and video and audio files. A piece of a file (`bytestart=`,
  `range=`) is offered as the whole file; the stream's own pieces (`.m4s`, `seg-12`) aren't listed.
- DASH streams download through the download engine, which joins the picture and the sound.
- Protected (DRM) media is left alone: it can be played and controlled, not grabbed.

### Tab groups
- **Drag a tab onto another and hold** until it lights up: let go and the two make a group (or the
  tab joins the other's group). Dropped on a group card, it joins that group. Every change can be
  undone from the message.
- **Select tabs** (tab switcher → ⋮): pick several tabs, then **Group** them or **Close** them
  together (with Undo, back in their groups).
- **Colours**: each group's page and its touch-and-hold menu have the six colours to pick from.
- **Touch and hold a group** for Rename, its colour, New tab in this group, Ungroup and Close group.
- A group's page has **Add tabs**, to tick tabs from elsewhere and bring them in.
- A new group asks for its name at once; **links opened in a new tab from a grouped tab open in
  that group**, next to its other tabs.

### Faster
- The script every page and frame runs is sent without its comments and indentation: a quarter
  smaller, even with this release's additions.
- **Pages ahead of the tap**: sites that say which page you'll open next (speculation rules:
  Google's results, WordPress, Shopify…) get it fetched or prepared in advance, as in Chrome.
- Google's sites (search, YouTube, their pictures and fonts) are known to speak QUIC (HTTP/3), so the
  first connection to them takes one round trip instead of two or three. Never through Tor.
- **Finishing a download** (moving it to Downloads) and **joining a stream's pieces** are done by the
  kernel instead of through the app: several times faster for big files, and cooler.

### Tests
- `MediaHubTest` (what a page reports, the notification starting only while playing on screen,
  muted and Off getting none, controls reaching the right frame, another tab taking over, closing
  the tab), `GrabGroupsTest` (sizes and formats from WordPress, imgix, Cloudinary, Google, X and
  Wikimedia grouped; different photos kept apart; measured pixels deciding; a video's qualities and
  a stream's playlists; ordering hundreds of copies), `TabGroupFlowTest` (dropping a tab on another
  and on a group, Undo, picked tabs grouped and closed with Undo, colours, links opening in the
  group) and `BookmarkStarTest` (tap, tap again with Undo, touch and hold) through the real app.
- Page-script tests in jsdom: `media-test.js` (32 checks: playing state and metadata, the controls,
  background play's visibility, the floating window's layout and its undoing, DRM, shadow DOM,
  sources found by content type through fetch and XHR), web-app Back in `back-forward-test.js`
  (19), picture and video copies marked together in `grabber-test.js` (12). 203 unit tests, all passing.

## 1.15.0

### Accounts, like Chrome's, to make sites that ask you to sign in a tap away
- **An account button on the home page**, beside the tabs (as in Chrome), and Accounts in the menu
  and at the top of Settings. Add a **Google, Microsoft, Apple, Proton, Tuta, Zoho or Yahoo**
  account, or **any other email** (GMX, Fastmail, Yandex, AOL, a company's or a school's…). Typing
  the address picks the service by itself.
- **Adding one signs you in to the service in Cookies.** Its own sign-in page opens in a new tab
  (you sign in there; Cookies never sees that password unless you save it in Passwords), and
  Cookies notices when you're done: back on the service's site, or sent on to the site that asked,
  with no password box left. From then on the service keeps you signed in inside Cookies, so a
  site's **"Sign in with Google / Microsoft / Apple" only asks which account to use**.
- **Your email, one tap away on any site.** When a site's sign-in or sign-up asks for your email,
  your accounts' addresses are offered above the keyboard (the service's own first on its pages,
  then your main account), next to saved passwords. Never filled by itself, never in private tabs
  or with Tor, and it can be turned off in Accounts.
- **Signed in somewhere else? Cookies offers to add it.** Sign in to one of these services anywhere
  in Cookies, a "Sign in with Google" pop-up for instance, and Cookies asks once whether to add
  that account. A bare username typed on Proton's or Yahoo's sign-in becomes the full address.
- **Each account**: open its inbox, manage it on the service's page, sign in again or sign out
  (Google and Microsoft sign out right away; the others open their page with Sign out), make it
  the main account (shown on the home page; its first name greets you when you haven't set a
  greeting name), edit its name and address, a picture from your gallery or its initials, and
  remove it. Clearing site data marks every account signed out.
- Accounts stay on the phone. Backups carry their addresses and names, never sign-ins, pictures or
  passwords.

### Tests
- `AccountProvidersTest` (which service an address or a page belongs to; sign-in pages told from
  the rest; look-alike domains refused), `AccountStoreTest` (kept, reloaded, ordered, removed,
  backed up), and `AccountFlowTest` through the real app: the home button, picking a service and
  typing an address in the sheet, adding an account and noticing the sign-in (not while a password
  is still asked), taking the address from the sign-in, the once-only offer after signing in
  elsewhere, leaving a sign-in page isn't signing in, your addresses in another site's form, and
  clearing site data. 182 unit tests, all passing.

## 1.14.0

### Pages that didn't load
- **A dropped or changed connection no longer ends on an error page.** Phones switch between Wi-Fi
  and mobile data and lose the network for a moment all the time; a page caught by that showed
  "This page didn't load" and waited for a tap. Now it loads again by itself, as in Chrome: within a
  second (at once when the network just changed), then after 4, 12 and 30 seconds, and as soon as
  the phone is back online (a page that failed while offline says "You're offline" and opens when the connection
  returns). Only the tab on screen is retried; real errors (a certificate problem, an address that
  can't be opened) still wait for you. The error page stays up, saying "Trying again…", instead of
  flashing WebView's grey error page in between.
- **A load that was replaced by another is no longer an error.** Tapping a second link, or a site
  sending you on, cancels the first load; if WebView reported that, Cookies covered the page that
  did load with an error page.
- **http:// sites with no HTTPS open in 3 seconds instead of hanging.** Cookies tries every http
  address over HTTPS first. Sites without HTTPS often drop the attempt silently, so the page hung
  for a minute or more before falling back. Now, as in Chrome, the plain address is used when the
  site hasn't answered over HTTPS within 3 seconds.
- **Articles a site sends you on to are no longer stopped as "ads".** To stop ad redirects, a page a
  script sent you to was checked against every ad rule, including path rules meant for files
  (/ads/, -banner-), which also match ordinary pages. Only an ad server's own address counts now.
- **Picture links that open a new tab work.** WebView reports a thumbnail's address, not its link's,
  so a tap on a picture link that opens in a new tab was taken for an ad pop-up and blocked. The
  page now tells Cookies which link the finger was on.

### Faster
- **The first page after opening the app no longer competes with Shields.** Building the full rules
  reads ~13 MB of lists, a second or more of a phone's processor, and it ran right when you opened
  the app and searched. With the saved host list already blocking ad and tracker servers, it now
  waits until the first pages have loaded (6 seconds at most) and runs at low priority.
- **App updates keep the saved host list.** The first launch after every update threw it away, so
  pages waited for the full rules. It's now only rebuilt when the lists themselves change.
- **Back stays instant after Shields loads.** Each time the rules finished loading, every tab's text
  size and dark-page setting was set again, to the same values, which made WebView drop the pages
  it keeps for Back. They're now only set when they change.

### Pull to refresh, rebuilt
- **It starts only when the page lets go of the pull**, as in Chrome: WebView reports when nothing on
  the page used the movement. A box the page scrolls, a map, a carousel or a page that keeps pulls
  for itself (CSS overscroll-behavior) keeps the gesture; before, a quick swipe up inside such a box
  could reload the page you were reading.
- **A shorter pull does it**: 100 dp of finger travel (it took 240 dp, a third of the screen).
- **A tick at the point of no return** (and another if you go back under it), a firm tap when it
  reloads, an arrow that fills as you pull, and a spinner that stays until the reload is under way.
- Sideways moves and two fingers (zooming) never pull; the spinner can't stay up for good.

### Haptics and animation, across the app
- **Every tap is felt and seen**: buttons, rows, menu items, dialog buttons, chips and tiles press
  in with a spring and give a light tap. Switches and checkboxes give Android's on and off feedback,
  sliders tick at each step, long presses buzz firmer, copying, bookmarking and starting a download
  confirm, and picking up a tab to move it feels like picking it up. Android 14's own feedback kinds
  are used where the phone has them, with the nearest older kind elsewhere; all of it follows
  Customize → Haptic feedback and the phone's Touch feedback setting.
- **Settings, Customize, the menu and sheets open with a cascade**: their rows rise in one after another.
- The tab counter swells and rolls its number when you open or close a tab; Reload turns its arrow
  once as it starts, and Reload and Stop swap with a small zoom.
- Reduce motion (Customize) turns the new movement off.

### Tests
- `AutoReloadTest` (which errors are retried, when, and how often), `LoadingRecoveryTest` (through
  the real app: a dropped connection retried and loaded, offline waiting for the connection, a
  replaced load, a real error, the 3-second HTTPS fallback (also after another page), picture
  links), `HostRuleTest`,
  `PullRefreshTest` (12 cases with real touch events), `HapticsTest` and `HapticComponentsTest`, and
  `tools/page-script-tests/pull-test.js`. 163 unit tests, all passing.

## 1.13.6

### No more strip at the bottom of web pages
- **Pages reach the bottom of the screen.** With Android's gesture navigation (the thin line at the
  bottom), a web page used to stop short of the edge: in the glass look a faded glass strip lay over
  the bottom of the page, and in the plain look an empty band sat under it. Now the page runs all the
  way down, behind the gesture line, as in Chrome.
- **With the three navigation buttons, nothing changes for the worse:** the page stops above the
  buttons (the glass look used to slide the page under them, behind the faded strip), so they never
  sit on the page's text.
- The home page is unchanged.

### Tests
- `BottomEdgeTest` opens a search results page with a gesture line and with three buttons, in both
  looks, and measures the gap under the page: none with the gesture line, exactly the buttons'
  height with them. It fails on 1.13.5 (a 48-pixel band in the plain look, the page under the buttons
  in the glass look).

## 1.13.5

### Faster searches and pages
- **Connections open ahead of time, as in Chrome.** When the address bar opens, the connection to
  your search engine opens too (and the page process starts if Android had stopped it), so the
  results don't wait for the address lookup, TCP and TLS once you press Go; typing a site's address
  does the same for that site. Touching a link to another site opens that site's connection during
  the tap, so search results and links start loading a few hundred milliseconds sooner on mobile
  networks. Only the connection: nothing is asked of the site until you tap. Never with Tor on,
  never to a site Shields blocks, at most once a minute per site and six per page.
- **List updates no longer slow pages down.** Every 4 days, 45 seconds after opening, Shields used
  to download all ~13 MB of lists in one go (unchanged ones included) and rebuild them at full
  priority while you browsed. Now each list's server is asked whether it changed (an unchanged list
  costs a few hundred bytes), downloads wait for moments when no page is loading, the rules are only
  rebuilt when something changed, and all of it runs on a low-priority thread.
- **The window rests.** On a page full of trackers the shield's glow breathed for as long as the
  page was open, which redrew the whole window (WebView draws the page in it) every frame. It now
  breathes three times and rests.
- **Back keeps more:** up to 6 pages for 10 minutes, as Chrome does.
- Updated to WebView library 1.18.0, which makes the above possible on current WebView versions;
  on older ones, Cookies falls back to looking up addresses ahead of time, as before.

Measured on the way: a Shields check takes about 9 microseconds per request (a few milliseconds per
page on a phone) and hiding rules 0.06 ms per page, so neither was what slowed pages.

### Tests
- `PreconnectorTest` (where and when connections open), `QuietScreenTest` (the UI stops asking for
  frames on a tracker-heavy page; fails on 1.13.4), `ListUpdateTest` (unchanged lists are 304s with
  no rebuild; automatic updates wait while a page loads). 124 tests.
- `tools/page-script-tests/preconnect-test.js`: touching a link to another site reports only its
  origin; same-site, script and mail links report nothing.

## 1.13.4

### Fixed: Back reloaded the page and lost your place
- **Pages you leave are kept for Back, as in Chrome.** WebView has Chrome's back/forward cache but
  only uses it when the app turns it on, and Cookies didn't: every Back built the page again from
  the start, and sites that load as you scroll (feeds, galleries, search results) came back at the
  top. It's on now, so Back and Forward show the page exactly as it was, video position included.
- **And they stay kept.** WebView throws away the pages it keeps whenever the app sets a page setting,
  even to the same value, and Cookies set the third-party cookie setting on every page load. It's
  now only set when it really changes. (The bridge to pages, start-of-page scripts and Shields
  don't stop pages from being kept; nothing of Cookies' uses `unload`.)
- **When a page can't be kept** (sites can opt out; older WebViews keep none), Back now takes you to
  where you were on it: pages report how far down you are, and the rebuilt page returns there once it
  has loaded enough to (waiting up to 8 seconds for content that loads as you scroll, holding the
  place while pictures above it load). It stops as soon as you scroll yourself, and leaves sites
  that restore their own place alone. Forward does the same.
- A page brought back as it was says hello again, so downloads through the page reach the right one.

### Tests
- `BackForwardTest` (where you were, per page: rebuilt vs kept pages, redirects on the way, fragments,
  expiry, capacity) and `BackFlowTest` (Back and Forward through the real activity). 117 tests.
- `tools/page-script-tests/back-forward-test.js`: the page part (reports, hello when kept, waiting
  for the page to grow, holding the place, your scroll wins, sites that do it themselves). 12 checks.

## 1.13.3

### Fixed: "The server had a problem (517)"
517 isn't an HTTP code: it's a site's (or its firewall's) own answer, typically to a request it takes
for a script rather than a browser. Cookies' downloads did look like one: no Accept, no languages, no
client hints, no Sec-Fetch headers, "Accept-Encoding: identity", HTTP/1.1 only, and from the Grabber
even a different user agent than the tab's.
- **Downloads now ask as the browser does:** Chrome's Accept, your languages, the same client hints
  pages get (sec-ch-ua, mobile, platform), Sec-Fetch-Dest/Mode/User and Upgrade-Insecure-Requests,
  with Sec-Fetch-Site worked out for every hop of a redirect; one-request downloads use HTTP/2 and
  compression like the browser; the Grabber uses the tab's own user agent (desktop mode included).
- **When a site still refuses** (403, 406, 412, 418, any code HTTP doesn't define such as 517 or
  Cloudflare's 52x, or a broken secure connection), **the page fetches the file itself:** the tab
  showing that site asks for it with the browser's own connection and cookies and hands it to the
  app in 256 KB pieces, each acknowledged before the next. Not used for "not found", rate limits or
  server errors, where it wouldn't help. If the page can't either (a file server elsewhere that
  doesn't allow it), the message says to retry from the page.
- **Files a page builds itself** (`blob:` downloads: generated PDFs, exports, chat media) used to
  fail with "can't be fetched separately". The page now hands them over the same way, and keeps them
  readable for a minute after it lets go of them, since "save" links usually do that at once.
- Errors with codes of a site's own now say so: "The site refused the download (517). Open the page
  in Cookies and retry from there."

### Tests
- `BrowserDownloadTest`: a guarded server that answers 517 unless a request looks like the browser's
  (1.13.2's request gets 517, the new one gets the file); header formats; which errors go through
  the page; the page route end to end (pieces, acks, name, a page's refusal, a page that's gone or
  silent, another tab's page unable to slip pieces in). 111 tests.
- `tools/page-script-tests/page-download-test.js`: the page part (waits for each ack, file arrives
  whole, cookies included, forms re-sent, refusals and network errors reported, built files kept
  past their release and never re-fetched). 13 checks.

## 1.13.2

### Fixed: YouTube videos stayed black
Three things stood in the way on m.youtube.com, any of which can stop the video:
- **YouTube was told the page wasn't on screen.** uBlock Origin's list sets
  `document.visibilityState` to `json:"visible"` on m.youtube.com (so videos keep playing when the
  screen is off). In uBO's syntax that means the text `visible`; Cookies' scriptlets didn't know the
  `json:` prefix and set the visibility to the literal `json:"visible"`, which is neither "visible"
  nor "hidden". `json:` values (11 rules across the lists) and the long form `{"value": …}` (4 rules)
  are now read as uBO reads them, and `as, function` / `callback` / `resolved` / `rejected` too.
- **Muted autoplay was refused.** WebView can only allow all autoplay or none, and Cookies chose none,
  so YouTube's muted start (the one with "Tap to unmute") was rejected. Autoplay now follows Chrome's
  rule: muted video may start by itself; video or Web Audio with sound waits until you've tapped or
  typed on the page (a page that tries gets the same "NotAllowedError" Chrome gives it).
- **Fingerprint protection could fail YouTube's bot check,** which decides whether the video is sent.
  It's now off on YouTube (as it is on sign-in and captcha pages), and elsewhere its changes no longer
  show: wrapped functions keep the browser's own `toString()`, name and length.

### Also fixed
- Several rules waiting for the same object (`ytInitialPlayerResponse.adPlacements`, `.playerAds`,
  `.adSlots`) replaced each other, so only the last one ran and some YouTube ads got through. They
  now all run.
- Protected (DRM) video was refused with a "Blocked a camera or microphone request" message. It's
  allowed now, as in Chrome; camera and microphone are still refused, and only they get that message.

### Tests
- `YouTubeTest`: no list blocks YouTube's player, video servers, bot check, thumbnails or embeds (ads
  still blocked); writes out the scriptlets the lists run on YouTube. 105 tests.
- `tools/page-script-tests/youtube-test.js`: those scriptlets on a simulated watch page (page counts as
  visible, ads pruned, the video's data and requests untouched, background pause defused), Chrome's
  autoplay rule, and the fingerprint guard (off on YouTube, invisible elsewhere). 22 checks; the
  previous version fails 8 of them.

## 1.13.1

### Fixed: the Grabber couldn't get files from download buttons like "EPUB, 545 KB"
Digital libraries, journals and file hosts often make download buttons whose address doesn't
name the file (`/dl/abc123`, `/download?id=5`) and that redirect to a file server, need you signed
in, count each visit, and hand out file addresses that work once. Four things went wrong:
- **The Grabber didn't list them.** It only knew links ending in a file extension or marked
  `download`. Now a link whose text names a format (EPUB, PDF, MOBI, AZW3, FB2, DJVU, CBZ, DOCX, ZIP,
  APK, MP3, MP4…) together with a size, the word "download" (in several languages), or a download-like
  address counts as a file. Its name comes from the page title with that format ("Yesteryear.epub",
  replaced by the site's own name when the download starts), and its size from the button ("about
  545 KB"). Nothing is fetched from such a link until you download it, since sites may count that
  as a download. AZW3, FB2, DJVU, CBZ/CBR, KFX, LIT and PRC links are recognised too.
- **Cookies went the wrong way.** A download sent the page's cookies as one fixed header: to every
  server in a redirect chain, and cookies set along the way (often needed on the next hop) were lost.
  Downloads now use the browser's own cookie store, host by host, and keep cookies set on the way.
- **"Download from a link" sent no cookies,** so a link that needs you signed in looked like a page
  with nothing on it. It now uses your cookies, finds such buttons inside a page, and says when a
  link leads to a sign-in page.
- **A sign-in, "limit reached" or "link expired" page could be saved as the file.** A download that
  gets a web page where a file was expected now stops with an explanation; a mislabelled file (sent
  as a web page but isn't one) is checked and saved, and .html downloads are unaffected.

Also: when a file address works only once (WebView uses it before handing the download over, or a
size check does), the download starts again from the tapped link, once. Buttons found by their text
download with a single request, so the site counts one download.

### Tests
- `ButtonDownloadTest`: a signed-in site with a ticket cookie on its redirect and a file server whose
  addresses work once (one visit, the server's file name, no site cookies sent to the file server;
  a tapped link whose address was used up; a pasted link; a sign-in page never saved; mislabelled
  files), recognising buttons, Grabber naming, the link check's page scan. 102 tests.
- `tools/page-script-tests/grabber-test.js`: the Grabber's scan on a library-style book page (finds
  the button and the formats in its menu, ignores articles, "Read online" and "Send to Kindle").

## 1.13.0

### New: built-in password manager
- **Save**: after a sign-in or sign-up goes through, a sheet offers to save (or update) the
  password, with the username editable. "Never here" stops asking on that site. A sign-in only
  counts once the password field goes away or the page moves on, so wrong passwords aren't offered;
  slow sign-ins (up to 15 s) still are. A pop-up sign-in that closes itself counts as done.
- **Fill**: saved sign-ins appear above the keyboard in sign-in forms (this site's first, then the
  rest of the site, most recently used first). A tap fills the username and password the way React,
  Vue and Angular forms notice. Two-step sign-ins remember the username from the first step.
- **Suggest strong password** in sign-up and change-password forms: 15 characters, upper and lower
  case, digits and a symbol, no look-alike characters, shorter only if the field demands it. It
  fills the "confirm" field too, never the current password.
- **Change password** forms update the saved account, found from the current password.
- **Passwords screen** (menu, or Settings): search, view (hidden until you tap the eye), copy (marked
  sensitive, so Android doesn't preview it), edit, delete; "never saved" sites; switches for saving,
  filling, and asking for the screen lock before each fill. It opens after your fingerprint, face or
  screen lock (valid two minutes), is hidden from screenshots, and closes when you leave the app.
- **Import / export**: CSV from Chrome, Brave, Edge, Firefox, Bitwarden, 1Password and similar
  (header detection, quotes and line breaks handled, Android-app entries skipped). Export writes
  Chrome's format after asking for the screen lock again.
- **Storage**: `passwords.enc`, AES-256-GCM with a key in Android's Keystore. If the key is ever
  lost (some phone resets), the file is kept aside and never overwritten; "Start over" begins anew.
- **HTTP sign-in** (routers, intranets): a sheet asks for the username and password instead of the
  page just failing; saved ones are filled in, and a new one is saved only after it works.

### Fixed: signing in with Google, Apple, Microsoft, Facebook and others
- Pop-up blocker: a pop-up to another site was blocked unless you had tapped a link to that site.
  Sign-in buttons open the provider's page from a script, so they were blocked. Pop-ups and
  redirects to sign-in pages (Google, Apple, Microsoft, Facebook, GitHub, Okta, Auth0, Cognito, any
  OAuth / OpenID / SAML request, Firebase) are now always allowed, and so is coming back from them.
- Shields blocked Facebook Login everywhere but Facebook's own sites (`connect.facebook.net` and
  `graph.facebook.com` in Cookies' own list). Now only the pixel (`fbevents.js`, `signals/`) and
  app events are blocked. A new test checks 45 sign-in, captcha and payment resources (Google
  Identity Services, Apple JS, MSAL, Facebook SDK, Firebase Auth, reCAPTCHA, hCaptcha, Turnstile,
  Arkose, Stripe, PayPal, Razorpay, Google Pay…) against every list Cookies loads.
- WebView told every site it was an app's WebView: the `X-Requested-With: app.cookies.browser`
  header and "Android WebView" among the client-hint brands. Google refuses sign-in from embedded
  WebViews and checks those. Both are gone (header removed where WebView supports it).
- Third-party cookies are blocked, which breaks sign-ins that keep their session in the provider's
  frame (Firebase pop-ups, Microsoft's silent sign-in). A site where you sign in through another
  site's account now gets them, for 30 days (Firefox's rule); Shields down on a site also allows
  them. Clearing browsing data forgets these.
- The anti-fingerprinting noise is off on sign-in and captcha pages (Google, Apple, Microsoft
  accounts, reCAPTCHA, hCaptcha, Cloudflare): randomized canvas and audio can fail their checks.

### Not possible
- Passkeys: Android lets only browsers on Google's approved list use them in a WebView.

### Tests
- `PasswordStoreTest` (encryption, unreadable files, matching, updates, import from 4 formats,
  export round trip, generator), `SignInTest` (the real filter lists), `PasswordFlowTest` (save,
  fill, update, never, pop-ups, the Passwords screen, through the real activity), sign-in cookie
  rule in `SettingsMigrationTest`. 92 tests.
- `tools/page-script-tests/passwords-test.js`: 28 cases of the page part in a simulated page
  (React-style fields, sign-up, change password, two-step, hidden trap fields, wrong and slow
  sign-ins, "show password" buttons).

## 1.12.3

### Fixed: touch and hold didn't offer to save some pictures
WebView only offers a picture when the finger lands right on an `<img>` and the site lets its
menu through. Photo viewers and galleries, like Britannica's, often don't. The start-of-page script
now finds the picture under the finger itself and the app shows its usual menu (download, open,
copy address, and the link too when there is one) when:
- a see-through layer covers the photo (for swiping or zooming);
- the photo is a CSS background;
- the photo has `pointer-events: none`;
- a transparent "protection" image (spacer.gif and the like) is laid over it;
- the site blocks the long-press menu;
- the site swallows the touch, so no menu ever comes (found after the phone's touch-and-hold delay);
- the picture is only in memory (`blob:`): it is handed over as data.

Ordinary cases are left to WebView as before, and text keeps its usual selection: nothing changes
when the finger is on text, on a plain link, or on a page's background. A page's report is believed
only during a real touch and hold on that tab, once per press, and only for http(s) or image data.

### Tests
- `tools/page-script-tests/longpress-test.js` runs 11 of these cases in a simulated page;
  `RelaunchFlowTest.pagePressOpensThePictureMenuOnlyDuringAHold` checks the app side. 72 tests.

## 1.12.2

### Renamed to Cookies throughout the code
- The Kotlin package is now `app.cookies.browser`. The app id was already `app.cookies.browser`,
  so this installs as a normal update.
- Classes and files: `CookiesApp`, `CookiesRoot`, `CookiesWebViewClient`, `CookiesChromeClient`,
  and the theme's `Cookies.colors`, `CookiesColors`, `CookiesTheme`, `CookieMark`.
- Resources: `Theme.Cookies`, `cookies_bg`, `cookies_accent`, and fonts `cookies_sans_*` and
  `cookies_serif_*`. Gradle project name: `Cookies`. Comments and the README say Cookies.
- The page script's "already ran" marker had a fixed name that any site could check for. It's now
  random per install, so it can't be used to spot this browser.
- Backups are saved as `cookies-backup`.
- The old settings file, the old backup format and the launcher icon's old name were kept for
  updating users until 1.16.2, which removed them.

### Tests
- `SettingsMigrationTest` checks that every kind of setting moves over, newer values win, and the old
  file is deleted; the backup test covers both formats. 71 tests, all passing.

## 1.12.1

### Fixed
- **Crash when opening a new tab after reopening the app on a website and closing that tab.** When
  the browser screen switched from a web page (with liquid glass on) to the home page or to no tab,
  two system-bar padding modifiers were inserted in front of the keyboard padding. In this Compose
  version that makes the insets it tracks refer to themselves, and measuring the screen recursed
  until a `StackOverflowError`. It only happened when the first thing drawn after opening the app was a
  web page, which is why it needed the app to be closed and reopened. The browser screen, toolbar,
  menu and find bar now each use one padding modifier that never changes place
  (`Modifier.barsPadding`), so switching glass, toolbar position, page, home page or no tab is safe.
- WebView feature calls that some WebView builds claim to support but then refuse (dark mode for
  pages, Safe Browsing, the page message bridge) can no longer crash a tab.

### Tests
- New `RelaunchFlowTest` drives the real activity and tab switcher in Robolectric: reopen on a site,
  close its tab, tap +; the same after the app sat in the background; and every layout change
  (glass on/off, toolbar top/bottom, page/home/no tab, menu, find bar) after reopening on a page.
  It fails with the `StackOverflowError` without the fix. 69 tests, all passing.

## 1.12.0

### Fixed: crashes
- **The app crashed when Android reclaimed the page process.** The engine warm-up WebView had no
  handler for its page process going away, so Android ended the whole app, most often while it sat
  in the background on the home page. Every WebView now handles it.
- **"This page stopped working" on every tab after coming back to the app.** When Android reclaims
  the page process (common in the background), pages now reload by themselves, like Chrome: at once
  for the tab on screen, otherwise when you open the tab. Only a page that crashes three times in a
  minute gets an error page. The dead view is removed from the screen immediately instead of on the
  next loop, so it is never drawn again.
- **Downloads could crash the app** when Android refused the foreground service (Android 15's daily
  data-sync limit, or a start from the background). The refusal is now handled.
- **Out-of-memory crashes with many tabs.** Background tabs beyond five sleep (history kept) and wake
  when opened; when Android asks the app to free memory, background tabs sleep first. The app also
  gets Android's larger memory limit, which a browser needs.
- History could be overwritten with only the pages visited while it was still loading at startup.

### Fixed: pages that needed a refresh
- **The first pages after opening the app stalled.** Every request waited up to 4 seconds for the
  filter lists to load, so search results and restored tabs hung half-loaded. Now the host list from
  the last launch loads in milliseconds, and no request ever waits more than 1.2 s in total.
- **Pages could stay blank or half drawn until reloaded** with liquid glass on. The live page was
  recorded into the glass layer (and drawn a second time, blurred, under menus), which made WebView
  skip frames. A live web page is no longer drawn through the glass layer.
- **Every page and every frame parsed a 565 KB script.** All ~14,000 generic hiding rules were
  embedded in the start-of-page script. Now pages report their classes and ids and get only the
  rules that match, like uBlock Origin; the script is about 16 KB. Sites that turn generic hiding off
  (`$generichide`) are now respected.
- The filter list update no longer competes with the first page loads (it waits 45 s), and on
  mobile data it waits for Wi-Fi unless the lists are over 12 days old.
- Removed `offscreenPreRaster` on the visible tab, which only used extra memory.
- A stale HTTPS-fallback state could send a later failed page to http on the same site.

### New
- **Private tabs** with their own cookies and storage (WebView profiles), no history, not restored,
  screenshots blocked, all data deleted when the last private tab closes.
- **Find in page**.
- **Search suggestions** from your chosen search engine (switch in Settings).
- **Full-screen video** rotates to landscape for wide videos and keeps the screen on.
- Typed addresses fall back to http when HTTPS fails; local addresses open over http.
- Theme changes and sleeping tabs keep the back/forward history.

### Tests
- The test suite compiles again (a stale call in `GlassRenderTest`) and two filter tests that never
  froze their engine now do. New `SpeedAndStabilityTest`. 66 tests, all passing.
