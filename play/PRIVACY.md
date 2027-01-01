# Cookies Browser privacy policy

This policy covers the Google Play edition of Cookies by Bhasmaasur, package `io.github.bhasmaasur.cookies.browser.play`.

For privacy questions, use the developer contact email on the Google Play listing or [request a private contact through GitHub](https://github.com/Bhasmaasur/Cookies/issues/new). GitHub issues are public. Please keep browsing records, email addresses, screenshots and other personal details out of the issue.

## What the developer can see

**Cookies sends no usage reports to Bhasmaasur, the developer.** You can use the browser without a Cookies account.

- **Identity and browsing.** Cookies doesn’t send the developer your name, email address, searches or browsing history. If you sign in to a website, that site can identify you.
- **App use.** Cookies has no developer-operated usage analytics. [Google Play may show the developer aggregate statistics](https://support.google.com/googleplay/android-developer/answer/139628) about installs, active users and time spent in the app. Google Play can also provide [crash and unresponsive-app reports](https://support.google.com/googleplay/android-developer/answer/9859174) from devices whose users have opted to share usage and diagnostics.
- **Privacy stats.** Your phone [counts blocked requests, HTTPS upgrades and blocked pop-ups](../app/src/main/java/app/cookies/browser/shields/ShieldsManager.kt). The developer doesn’t receive these totals. **Customize → Privacy stats** controls whether they appear on your home page.
- **Local crash reports.** Cookies [saves its own report on your phone](../app/src/main/java/app/cookies/browser/data/CrashLog.kt). It can include exception messages, stack traces, Android’s reason for closing the app, memory use and a count of open tabs. Diagnostic text can contain private details. Review and remove them before you choose to share a report.

**Is Cookies a zero-knowledge system?** The privacy promise here is specific to developer tracking. Cookies leaves out usage analytics and makes no claim of [cryptographic zero knowledge](https://csrc.nist.gov/glossary/term/zero_knowledge_proof) or complete anonymity online.

## On your phone

Normal tabs can keep history, saved pages, search history and a list of previously
open tabs. Cookies can also save bookmarks, account names and addresses, pictures,
website data, preferences and download records. The password store uses Android
Keystore. Set a screen lock and enable the option to require it before filling a password.

Private tabs use a separate WebView profile where supported. Closing the last
private tab requests cleanup. A new private session uses a different profile.
Closing a tab does not remove files you downloaded, text you copied, bookmarks
you made or records kept by websites and network operators. Pending or failed downloads from normal tabs can keep file addresses, referring pages, custom headers and submitted form fields in local download records.

Downloads and links from a private tab use that tab’s cookies, never your normal
sign-ins. Cookies keeps no record of them on the phone, and the notification and the
Downloads page say only “Private download” outside your private tabs. One that isn’t
finished when Cookies is closed is forgotten, with what it had so far. The finished
file is in **Downloads → Cookies** like any other, where other apps can see it.

### WhatsApp Status and downloaded files

When you tap **Download from a link → WhatsApp Status**, Android asks you to choose a folder. Select only WhatsApp’s `.Statuses` folder. Cookies remembers the folder you grant access to and reads its photos and videos on your phone. It doesn’t sign in to WhatsApp or send those files to the developer.

Tapping **Save** makes a separate copy in **Downloads → Cookies**. That copy can remain after the status disappears from WhatsApp. Delete unwanted copies from your phone’s file manager.

## When the app connects

| Feature | What leaves the device |
| --- | --- |
| Browsing, search and sign-in | The destination receives your request and data you submit. Your network address is visible to services you contact directly. A website can keep its own records. |
| Suggestions and early connections | Both start on. **Search suggestions** can send what you type to your search engine before you press Search. **Connect to sites early** can contact a site before you open it. Turn either off in **Settings → Search**. Both are disabled in private tabs and with Tor. |
| Android System WebView | WebView may use Safe Browsing. If you opt in to sharing usage and diagnostics with Google, [WebView may send usage statistics and crash reports to Google](https://developer.android.com/develop/ui/views/layout/webapps/webview-privacy). |
| Blocking | Cookies checks requests against filter lists on your phone. Updates can contact GitHub, EasyList, Fanboy, Adblock Plus, AdGuard, jsDelivr, regional list providers and the hosts of lists you add. Cookies uses your phone’s language and region settings locally to select default lists. Providers can see which list was requested and the network address used to request it. Your own rules and choices under **Hide a part** stay on your phone. |
| Reading view and Listen | Nothing more than the page itself: Cookies finds the article on your phone. **Listen** uses the voice you chose in Android's settings. Some of those voices work online. |
| Translate | Only when you tap it. Google Translate then opens the page for you, so Google sees its address and text. The site doesn't get your sign-in there. |
| App and media engine updates | Google Play delivers both as part of the app. To offer a new version, Cookies asks the Google Play app on your phone when you open Cookies or come back to it, and every hour while you use it. Google Play then does the checking, asking, downloading and installing. [Google says](https://developer.android.com/guide/playcore/in-app-updates#data-safety) it uses information about the device, the app’s version and the app’s installed parts for this, encrypts it, doesn’t pass it on to third parties and deletes it after a fixed time. The developer gets none of it. Cookies doesn’t ask while a private tab is in front or Tor is on. This edition does not check GitHub for app or media engine releases. Opening the privacy policy loads GitHub. |
| Profile photos | On supported account pages in regular tabs, Cookies can save a thumbnail linked to your saved email address. For Google accounts added to Cookies, it can automatically check for missing or outdated photos after sign-in or when you return to the app. It uses your existing Google sign-in cookies to ask accounts.google.com which accounts are signed in and matches the returned addresses on your phone. It can fetch the public thumbnail from Google without cookies or a referrer. Choosing a gallery photo or **Use initials instead** stops syncing that picture. Photos stay out of backups. |
| Home quotes | Home readings start on. Cookies fetches quotes in batches from ZenQuotes. Sanskrit passages and lessons come with the app. The rotation is saved locally. Turn them off in **Customize → Quotes**. |
| Passkeys | Off unless you turn them on under **Settings → Accounts & passwords**. When a website then asks for a passkey, Android passes the request and the website’s address to your password manager. Cookies never sees or stores a passkey. |
| Link checks and downloads | **Download from a link** can check an address as soon as you paste it or shortly after you stop typing. The site and its media hosts may receive requests before you start a download. Requests can include site cookies, the referring page address, custom headers and, for downloads started by a form, resubmitted form fields. Downloads and links from a private tab use and update only the private tabs’ cookies. |
| Grabber | Opening Grabber can contact the page’s media hosts to check files and reload images for comparison on your phone. Opening or saving an original can contact another site. |
| Media playback | Cookies may fetch cover art or a video poster from an address supplied by the page. Android media controls and notifications can show the title, artist, site and artwork. |
| YouTube and SponsorBlock | You can browse and watch YouTube videos. The Google Play edition blocks YouTube downloads. Checking a link can still contact YouTube, even if the download is refused. In version 115, the **Cut out sponsor segments** option is visible and off by default. The media engine filters out YouTube videos before the SponsorBlock lookup, so selecting this option does not trigger a SponsorBlock request for those videos. |
| Tor | Turning this on starts Tor connections. This app does not provide the full protections of Tor Browser. |
| Voice input and sharing | Android passes the requested information to your chosen voice or sharing app. |

## Control your data

- Use **Settings → Privacy & security → Clear browsing data now** to clear normal browsing data. Close open tabs as well to prevent active sites from writing fresh data. Manage saved passwords, bookmarks, account records and downloaded files separately.
- **Settings → Library & backup → Back up & restore** can export names, email addresses, bookmarks, preferences, site choices and optionally history to a readable file. It excludes passwords and signed-in sessions. Store backups privately.
- A password CSV export is readable by anyone with access to the file.

## Retention and security

Cookies stores browser data in the app’s local Android storage. Data such as saved passwords and bookmarks can remain until you remove it. Clear app storage in Android settings or uninstall this edition to erase its local app storage. Downloads and exported files in shared storage remain until you delete them separately. The GitHub edition has separate storage.

There is no developer account or central browsing history to delete. If you send support information yourself, the service you use can retain copies. Contact the developer through the channels above to request deletion of support information held by the developer. Websites and external services set their own retention rules. Clearing Cookies on your phone cannot erase data already received by them.

Use HTTPS where available. Ordinary HTTP traffic may be visible to others on the network. Keep Android, WebView and Cookies updated. Only share exported files with people you trust.
