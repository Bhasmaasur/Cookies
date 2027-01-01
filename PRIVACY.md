# Cookies privacy guide

## What the developer can see

**Cookies sends no usage reports to Bhasmaasur, the developer.** You can use the browser without a Cookies account.

- **Identity and browsing.** Cookies doesn’t send the developer your name, email address, searches or browsing history. If you sign in to a website, that site can identify you.
- **App use.** Cookies doesn’t report active user counts, how often you open the app or how long you browse. [GitHub shows download totals for release files](https://docs.github.com/en/rest/releases/releases). One person can download the same file several times without ever opening the app.
- **Privacy stats.** Your phone [counts blocked requests, HTTPS upgrades and blocked pop-ups](app/src/main/java/app/cookies/browser/shields/ShieldsManager.kt). The developer doesn’t receive these totals. **Customize → Privacy stats** controls whether they appear on your home page.
- **Crash reports.** Cookies [saves its own crash report locally](app/src/main/java/app/cookies/browser/data/CrashLog.kt). If Android itself closed Cookies while you were using it, the report has the reason Android gives and how many tabs were open, never which ones. You decide whether to share it and with whom. Remove private details before sharing.

**Is Cookies a zero-knowledge system?** The privacy promise here is specific to developer tracking. Cookies leaves out usage analytics and makes no claim of [cryptographic zero knowledge](https://csrc.nist.gov/glossary/term/zero_knowledge_proof) or complete anonymity online.

## On your phone

Normal tabs can keep history, saved pages, search history and a list of previously
open tabs. Cookies can also save bookmarks, account names and addresses, pictures,
website data, preferences and download records. The password store uses Android
Keystore. Set a screen lock and enable the option to require it before filling a password.

Private tabs use a separate WebView profile where supported. Closing the last
private tab requests cleanup. A new private session uses a different profile.
Closing a tab does not remove files you downloaded, text you copied, bookmarks
you made or records kept by websites and network operators. A shared download
manager handles saved files. Avoid saving sensitive files from a private session.

### WhatsApp Status and downloaded files

When you tap **Download from a link → WhatsApp Status**, Android asks you to choose a folder. Select only WhatsApp’s `.Statuses` folder. Cookies remembers the folder you grant access to and reads its photos and videos on your phone. It doesn’t sign in to WhatsApp or send those files to the developer.

Tapping **Save** makes a separate copy in **Downloads → Cookies**. That copy can remain after the status disappears from WhatsApp. Delete unwanted copies from your phone’s file manager.

## When the app connects

| Feature | What leaves the device |
| --- | --- |
| Browsing, search and sign-in | The destination receives your request and data you submit. Your network address is visible to services you contact directly. A website can keep its own records. |
| Suggestions and early connections | Both start on. **Search suggestions** can send what you type to your search engine before you press Search. **Connect to sites early** can contact a site before you open it. Turn either off in **Settings → Search**. Both are disabled in private tabs and with Tor. |
| Android System WebView | WebView may use Safe Browsing. If you opt in to sharing usage and diagnostics with Google, [WebView may send usage statistics and crash reports to Google](https://developer.android.com/develop/ui/views/layout/webapps/webview-privacy). |
| Blocking | Cookies checks requests against local filter lists. Updates to these lists contact GitHub, EasyList, Fanboy, Adblock Plus, AdGuard, jsDelivr and the makers of some regional lists. For your phone's languages and country, the list for that region is on by itself. A new install also starts with the lists for chat bubbles, newsletter pop-ups and share buttons. You can turn each off in **Settings → Shields**. The ones you add under **Settings → Shields → Your rules & lists** come from their makers' own addresses. Whoever provides a list can see that it was asked for and from which network address. What you hide with **Hide a part** and your own rules stay on your phone. |
| Reading view and Listen | Nothing more than the page itself: Cookies finds the article on your phone. **Listen** uses the voice you chose in Android's settings. Some of those voices work online. |
| Translate | Only when you tap it. Google Translate then opens the page for you, so Google sees its address and text. The site doesn't get your sign-in there. |
| App updates | Cookies checks GitHub for a stable release while the app is open. It checks the latest release link when you open or return to Cookies and about every minute during browsing. It requests release details if needed. Automatic checks start on unless you previously saved a different choice. Automatic checks skip private tabs and Tor. Turn them off or check manually in **Settings → About Cookies**. After a failed check, Cookies can retry after a minute or wait longer if GitHub limits requests. The request excludes browsing cookies and history. Release details and reminder times stay on this device. Only tapping **Update** downloads the APK. In F-Droid builds these checks start off, and Cookies asks before it contacts GitHub. |
| Profile photos | When you visit a supported account page in a regular tab, Cookies can save a thumbnail labelled with your saved email address. For a Google image on a separate host, it may request the displayed public thumbnail from Google without cookies or a referrer. If you're signed in to Google in Cookies and added that account under **Accounts**, Cookies asks accounts.google.com for your signed-in accounts, as Google's own pages do, and keeps the photo that belongs to the email you saved. This uses the sign-in you already have there. Cookies does not send your email to an avatar directory. Choosing a gallery photo or **Use initials instead** stops syncing that picture. Photos stay out of backups. |
| Home quotes | Home readings start on. Cookies fetches quotes in batches from ZenQuotes. Sanskrit passages and lessons come with the app. The rotation is saved locally. Turn them off in **Customize → Quotes**. |
| Passkeys | On for new installs. If you had Cookies before, your choice stays. Turn them on or off under **Settings → Accounts & passwords**. When a website asks for a passkey, Android passes the request and the website’s address to your password manager. Cookies never sees or stores a passkey. |
| Downloads and media | Pasting a link in **Download from a link**, opening Grabber or starting a download contacts the site and its media hosts. To combine duplicates, Grabber loads the page's pictures again in the size the page shows and compares them on your phone. An original on another site is contacted when you open or download it. The link is read as soon as you paste it, or shortly after you stop typing. Some requests use existing site cookies. Downloads use a shared manager, including from private tabs. The media engine ships with the app. |
| Video engine updates | When **Download from a link** opens, Cookies looks at yt-dlp's release page on GitHub for a newer version, once a day at most. It does so by itself only while **Tell me about new versions** is on in **Settings → Downloads**, and never in private tabs or with Tor. The request carries no cookies and doesn't say which link you pasted. Only tapping **Update** downloads the engine. In F-Droid builds this starts off, and Cookies asks before it contacts GitHub. |
| Cut out sponsor segments | Off unless you turn it on for a download. The engine then asks sponsor.ajay.app where the segments of a YouTube video are, using a shortened hash of the video's ID. |
| Tor | Turning this on starts Tor connections. This app does not provide the full protections of Tor Browser. |
| Voice input and sharing | Android passes the requested information to your chosen voice or sharing app. |

## Control your data

- Use **Settings → Privacy & security → Clear browsing data now** to clear normal browsing data. Close open tabs as well to prevent active sites from writing fresh data. Manage saved passwords, bookmarks, account records and downloaded files separately.
- **Settings → Library & backup → Back up & restore** can export names, email addresses, bookmarks, preferences, site choices and optionally history to a readable file. It excludes passwords and signed-in sessions. Store backups privately.
- A password CSV export is readable by anyone with access to the file.
- App installations require Android approval. After an update you can revoke the permission to install unknown apps for Cookies in Android Settings.
