# Cookies changelog

What changed since 1.30.0. For 1.29.0 and before, see the [notes of older versions](docs/OLDER-VERSIONS.md).

## 2.5.1

- **Cookies could close by itself when you opened a link on a page.** Some sites ask the browser to open their links unseen before you tap one. Tapping such a link could make the phone's web engine close the whole app. Cookies now opens a page only when you do.
- **The report after Cookies was closed by the phone** now says which part failed and how much was open. Before, that line could be unreadable. Nothing is sent by itself.

## 2.5.0

**A new logo, and a look for day and night.**

- **Sky is the new logo:** a white cookie on the blue sky that Sunflower had, with the sky in its holes.
- **The whole app wears it.** By day there's a light blue sky with the sun and white clouds. In the dark themes there are stars, and the white cookie on your home page is the moon. With the theme on System, it changes with your phone.
- **The logo is in every place now:** in notifications and the status bar, on top of the update window, in the game for when there's no internet, beside what's playing when it has no picture, in the settings, the reading view and on the page for a blocked site.
- **You keep your own icon** if you chose another one. Sunflower is still there, under **Settings → Customize → App icon**, with all the others.

## 2.4.7

**Many tabs and windows at once.**

- **Cookies could close by itself with many tabs or windows open.** Pages opened in the background, and pages that open their links in a new tab, all stayed awake at the same time, until the phone had no memory left. Now only a handful are awake, however you opened them. The others wait and load when you go to them, and a tab you've already used comes back with its history.
- **It looks at how much memory the phone has left,** and keeps fewer pages awake when there's little. Newer Android versions no longer tell an app on the screen that memory runs short.
- **The page that opened the tab you're on stays awake,** so a payment or a sign-in can still report back to it.
- **If the phone itself closes Cookies while you're using it,** the next start tells you why, and you can copy or share that. Nothing is sent by itself.

**The game for when there's no internet is harder.**

- **Birds.** Some fly low, so jump. Some fly high, so stay down. Further on, some come in high and dive.
- **Dinosaurs.** Raptors run at you, alone and in pairs. There's a stegosaurus, a pterodactyl, and T. rex.
- **A bird right above a mug or the butter:** only a short tap gets you through between the two.
- **It starts faster,** speeds up sooner and leaves less room between one thing and the next. There's always a way through.

## 2.4.6

**Uploads and downloads.**

- **An upload goes on behind another tab,** in another app and with the screen off. Most sites send a big file in pieces, and the page itself asks for each next one. Cookies put that page to rest as soon as you looked elsewhere, so an upload crawled or stood still. Now it stays awake until the file is sent.
- **If Android refuses to keep an upload or download going in the background,** Cookies asks again. Before, it asked once.
- **The phone no longer dozes off** in the middle of a download when its screen goes dark.
- **Files that only a page can fetch** arrive faster: the page sends several pieces at a time, where it used to wait for an answer after each one. They also go on when you open another tab.
- **Downloads are lighter on the phone,** with far fewer small writes to its storage. That shows most on a fast connection.
- **A download waiting for Wi-Fi** no longer wakes the phone again and again while another one waits for its time.

**A steadier screen.**

- **The line that shows a page loading** no longer runs backwards across the screen at the start of each page.
- **Pull to refresh:** the circle could stay on the page after it had reloaded, or fade away in the middle of the next pull.
- **Sheets slide away** when you tap a button in them. They used to be gone from one moment to the next.
- **The shield in the address bar** fills with its new colour from the bottom up, as it was meant to.
- **The tabs open at the one you're on,** not at the top of a long list.
- **Closing a group** no longer shows it with "0 tabs" for a moment.

**Also fixed.**

- **A wrong password** for a router or another site that asks in a window of its own: Cookies asks again now, also when the answer comes at once.
- **Listen** in the reading view got stuck if you stopped it and started it again while the voice was still getting ready.
- **Grabber** left previews and sizes blank until you restarted Cookies if the connection had dropped for a moment.

## 2.4.5

- **One clear icon for each folder in Shields.** It shows what the folder's name says, in place of four tiny ones.
- **Everything against ads is in one folder.** "Ad lists by language" is now called "Block Ads by Languages" and has moved into **Ad & tracker blocking**.
- **Cookies could close by itself as it started,** on Android 14 and older, when the phone was changing its colours at that moment. That's fixed.

## 2.4.2

**Stronger blocking.**

- **uBlock Origin's own scripts.** Rules that switch off a site's ads and "turn off your ad blocker" walls now run uBlock Origin's own code. Before, Cookies had its own version of the most common ones.
- **Players from other sites** in a page get the same protection as the page. That's where streaming sites like to put their pop-ups.
- **Kinds of rules that were passed over now count:** fake shops and banks named by how their address begins, rules that must win over exceptions, rules about what a page may load, and link shorteners that say where they lead.
- **Cookie notices:** EasyList's list joins uBlock Origin's, 28,000 rules more.
- **"Open in app" banners** are hidden from the start. So are ads on sites in your phone's languages.
- **Hide distractions** under **Settings → Shields** takes away YouTube Shorts, YouTube suggestions, AI suggestions or share buttons. **Pop-up & banner blocking** can hide chat bubbles and newsletter pop-ups too.
- **Who was blocked** shows the names behind the number on the shield.

**Hide a part of a page.**

- **Tap anything on a page** and it stays away on that site. One small bar has all you need. It keeps off what you've picked, and you can drag it out of the way.
- **Preview** shows the page without it before you decide.
- **From where you are:** hold a link or a picture and choose **Hide on this site**, or mark some text and choose **Hide**.
- **Hidden by you** lists what you hid on each site, with a switch for each part. The list can be saved to a file and added from one. In a private tab, what you hide is forgotten with the tab.

**New for pages.**

- **Reading view:** the article and nothing else, in type and on paper you choose. **Listen** reads it aloud.
- **Translate** puts a page into any of 60 languages, with Google Translate.
- **The ⋮ menu** has a grid for what you do with a page, so it fits on the screen without scrolling.
- **Slide along the address bar** to get to the next tab. **Closed tabs** brings back what you closed.
- **Add to phone** puts a page on your home screen.
- **Pages run to the edge of the screen.** A page with a row of buttons of its own, such as YouTube's lists, stops above the bar at the bottom so you can reach them. It stayed that way on the next screens too, with a plain strip where the page should be. Now the strip goes when the buttons do, and small things that float over a page, such as a chat bubble, move up above the bar.

**Downloads.**

- **They wait for you:** for Wi-Fi, for an hour or for the night.
- **They go on by themselves** when the connection comes back, also if Cookies was closed meanwhile.
- **Speed limit,** so that others in the house can go on watching.
- **Several links at once** in Download from a link.

**Settings, tidied up.** Shields and Filters are one page now, with six folders that each open a page of their own. Security and Privacy & Tor are one folder: **Privacy & security**.

**Cookie Roll.** No internet? Play while you wait: your own cookie, in black and white squares, rolls along a line and jumps over what stands there. Tap to jump, hold to jump higher.

**Faster and smoother.**

- **Quick from the first start.** Android used to run a new version slowly until the phone had spent a night on the charger. On Android 15 and newer, Cookies is now made ready while it's installed.
- **The home page comes to rest.** The glow behind the cookie redrew the whole screen for as long as the page was open. Now it breathes twice and stays, which saves battery.
- **Less to do at every start.** The filter lists are read with much less work, and the web engine starts after the first screen is there, not before.
- **Menus, tabs, the address bar and long lists** react sooner, and so does the Grabber on pages with hundreds of pictures.

**Fixed:**

- **Leaving Cookies in its first second or two** could end in a crash.
- **The number on the shield and the videos in the Grabber** start again with every page. After opening another site from the address bar, the last page's were still there.
- **Leaving Wi-Fi in the middle of a download** no longer ends it when the site can't resume files. Cookies fetches such a file again by itself.
- **A tab that came back after a rest** had some of a site's ads again until the page was reloaded.
- **A phone without free space** no longer closes Cookies in the middle of a large download.
- **Google Play services updating itself** no longer closes Cookies. Cookies asked it for an emoji font at every start, and it doesn't any more.
- **Pausing a download and resuming it at once** no longer ends in an error.
- **Undo after closing a tab** brings back its Back history too. A tab that was in the background returns there.
- **Closing a group or several tabs** no longer loads each of the others for a moment.
- **Links and searches from other apps** show up even when Settings, the menu or the address bar was open.
- **A video in full screen** ends when you change to another tab.
- **Download image** also saves pictures that are part of the page itself. Before, it said that it couldn't.
- **Bringing in thousands of bookmarks** takes a moment, and the Bookmarks page opens afterwards in every case.
- **Bookmarks, passwords and history** stay whole if the phone switches off while they're being saved.
- **Night** colours the edge of the screen black from the first moment.

## 2.3.0

**Search with another engine, just this once.** While you type in the address bar, Brave, Google, YouTube and DuckDuckGo wait above the keyboard. Tap one and it searches there. Your usual search engine stays as it is.

- **Choose which icons show,** from none to all eleven, with the gear next to them or under **Settings → Search → Icons above the keyboard**.
- **YouTube is new there.** It searches YouTube only, so it can't be your usual search engine.
- **With the phone on its side,** the icons are beside the address, so that they don't cover the suggestions.

**A newer video engine without a new Cookies.** When YouTube or another site changes, **Settings → Downloads → Video engine** gets the newest yt-dlp, about 3 MB.

- **Checked before it's used:** Cookies checks the signature of its makers and starts it once. If it ever fails to start, the engine that came with Cookies takes over.
- **A download that the engine couldn't read** offers a newer one: **Update engine and try again**.
- **An update of Cookies now always brings its newer engine.** Before, the phone kept the copy it unpacked the first time.
- **"Not a bot" errors say what they are:** the site doubts the connection, so a newer engine or signing in doesn't solve them.

**Download from a link is much faster.**

- **YouTube's player script** used to be worked through from the beginning for every video, most of the wait. The phone's web engine does that now, and Cookies keeps the result until YouTube changes the script. The engine itself is loaded while you paste.
- **The title and picture come first,** and you can press the button without waiting for the rest. The download then uses what was already read.
- **Closing Download from a link and opening it again** doesn't start over.
- **Going back from See files and WhatsApp Status:** there's an arrow at the top, and the phone's Back returns to the link before it closes the sheet.
- **Add to queue** is now called **Start Downloading**.

## 2.2.1

- **Choose several files at once** when a website takes more than one, as GitHub does for a release. Before, picking two gave the page nothing.
- **Uploads go on at full speed when you leave Cookies** or the screen turns off. Before, they stood still after about ten seconds, until you came back. A small notification shows how much has been sent, and goes away when it's done.
- **Pictures and videos to upload are picked from the phone's file list,** also from Android 13 on. That avoids an Android error that could stop such an upload halfway.
- **Passkeys (new, off at first):** turn them on under **Settings → Accounts & passwords**, and websites such as GitHub offer to sign you in with one. Your password manager decides which browsers it answers. Google Password Manager has to approve Cookies first.

## 2.2.0

**Sunflower is the new logo.** Cookies starts out with it, and with its look. If you chose another icon, you keep it. Golden is still there under **Customize → App icon**.

**Slide YouTube's video down to watch it on its own,** as in YouTube's app. The video follows your finger to the middle of a black screen while the page fades out, without a white flash and without turning the picture sideways. Slide it up, or go back, and the page is where you left it.

**More protection, on every website and without a switch to find:**

- **Links open without tracking codes.** The part of an address that tells a site who you are (`fbclid`, `gclid`, `igsh` and 60 more) is taken off before the page opens, whether you tapped the link, typed it or came from another app.
- **Tracking stops are skipped.** A link that leads through an ad or click counter opens the page it's meant for, straight away. The same goes for Google's AMP copies.
- **Your phone and home network are closed to websites.** A page can't look for your router, printer or cameras, or talk to apps on your phone.
- **Your phone is harder to recognise.** Its graphics chip, 3D drawings, sound, battery and connection no longer tell it apart from others.
- **Trackers can't hide in the background.** What a site's service worker asks for goes through Shields too.
- **Per site, with the shield:** Forget when closed deletes everything the site stored when you close its last tab. Block scripts is the strictest choice.

**The page runs to the bottom of the screen.** The blurred strip behind the bottom bar is gone, and only the bar floats over the page. On sites with buttons of their own down there, the page stops above the bar so that you can tap them.

**Hold a button at the bottom for more.** Each of the five now opens a small menu that grows out of it. Keep your finger down, slide to an item and let go to pick it.

- **Home:** the top of the page, Home in a new tab, or Customize.
- **Bookmarks:** bookmark the page you're on, History or Downloads.
- **Search:** Paste and go with what you copied, Find in page, or the search settings.
- **Tabs:** a new tab, a new private tab, or close the one you're on.

**Your Google photo shows up in Accounts.** Cookies now gets it right after you sign in, without opening another page. Before, your initial stayed.

**Night is always black and Dark is always dark,** also with a background colour of your own. A light colour used to stay light in both. Dark now shows a deep shade of it, and Night leaves it out.

**Smoother throughout:**

- A new theme, colour or icon fades in over the whole screen at once, instead of part by part.
- The strip at the end of a page no longer goes blank for a moment as the address bar slides away.
- Going from the home page to a website and back, nothing jumps, and the page you had open before doesn't flash up first. A new tab opens without a grey flash.
- Settings, History and the other screens no longer uncover themselves from a corner.
- Menus and sheets stay clear glass until they're gone, and the blur behind a sheet comes and goes with it.
- The glass bars pass from one colour of the page to the next, and no longer turn yellow while a page loads.

**Websites:**

- On about 300 sites the ad blocker read some of its rules wrongly and could hide more than the ads. On The Times of India that was nearly the whole front page.
- When a site turns you away without a word ("too many requests"), Cookies says what happened, instead of Android's grey error page.

## 2.1.1 (private test)

- **Cookies no longer opens with a black screen in the Light theme.** The window has the light colour of your look from the first moment until the page is there.
- **The Accounts sheet is redesigned.** The services sit in an even grid of coloured glass, with one line that says what they're for. Pick one, and the next sheet is about that service alone. With an account added, it's at the top with Inbox and Manage below it, and a plus adds another.

## 2.1.0

- **Your app icon now changes the look of the whole app.** Pick one, and the buttons, pages, cards, glass bars, menus and Settings take on its colours. The home page gets a drawing of its own: waves for Ocean, sprinkles for Donut, bats for Halloween, lanterns for Eid, a sky of stars for Moon. All of it works with Light, Dark and Night. **Golden** keeps the plain colours you know.
- **36 new icons, 80 in all.** New are the Treats (Donut, Macaron, Waffle, Rainbow and more), Gems (Emerald, Ruby, Sapphire, Amethyst, Opal), and icons such as Galaxy, Moon, Kitty, Gingerbread, Halloween, Eid, Easter, Lotus and Sunflower. You'll find them under **Customize → App icon**.
- **If you use another icon than Golden,** the app takes on its look with this update. Colours you mixed yourself stay until you choose another icon, and the message that follows lets you keep them even then.
- The screen you see while Cookies starts has the colour of your look too (Android 13 and later).

## 2.0.1 (private test)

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

## 1.31.0 (private test)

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
