# Cookies changelog

What changed since 1.30.0. For 1.29.0 and before, see the [notes of older versions](docs/OLDER-VERSIONS.md).

## 2.1.1

- **Cookies no longer opens with a black screen in the Light theme.** The opening screen has the light colour of your look from the first moment, and the page follows without a dark gap in between.
- It puts itself right as well: if your phone still had the black screen of the Night theme stored, that ends with this update.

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
