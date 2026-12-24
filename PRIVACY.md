# Cookies privacy guide

## What the developer can see

**Cookies 1.22.0 sends no usage reports to Bhasmaasur, the developer.** You can use the browser without a Cookies account.

- **Identity and browsing.** Cookies doesn’t send the developer your name, email address, searches or browsing history. If you sign in to a website, that site can identify you.
- **App use.** Cookies doesn’t report active user counts, how often you open the app or how long you browse. [GitHub shows download totals for release files](https://docs.github.com/en/rest/releases/releases). One person can download the same file several times without ever opening the app.
- **Privacy stats.** Your phone [counts blocked requests, HTTPS upgrades and blocked pop-ups](app/src/main/java/app/cookies/browser/shields/ShieldsManager.kt). The developer doesn’t receive these totals. **Customize → Privacy stats** controls whether they appear on your home page.
- **Crash reports.** Cookies [saves its own crash report locally](app/src/main/java/app/cookies/browser/data/CrashLog.kt). You decide whether to share it and with whom. Remove private details before sharing.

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

## When the app connects

| Feature | What leaves the device |
| --- | --- |
| Browsing, search and sign-in | The destination receives your request and data you submit. Your network address is visible to services you contact directly. A website can keep its own records. |
| Suggestions and early connections | Both start on. **Search suggestions** can send what you type to your search engine before you press Search. **Connect to sites early** can contact a site before you open it. Turn either off in **Settings → Search**. Both are disabled in private tabs and with Tor. |
| Android System WebView | WebView may use Safe Browsing. If you opt in to sharing usage and diagnostics with Google, [WebView may send usage statistics and crash reports to Google](https://developer.android.com/develop/ui/views/layout/webapps/webview-privacy). |
| Blocking | Cookies checks requests against local filter lists. Updates to these lists contact GitHub and EasyList. |
| App updates | A manual check or opt-in daily check contacts GitHub. Web browsing cookies and history are not included. The APK is fetched only after you tap Download. Automatic checks skip private tabs and Tor. |
| Home quotes | Quotes start on. Cookies fetches them in batches from ZenQuotes and saves them on your phone. Turn them off in **Customize → Quotes**. |
| Downloads and media | The app contacts the selected site and its media hosts. Some downloads need your existing website sign-in. The media engine is included with app releases. |
| Tor | Turning this on starts Tor connections. This app does not provide the full protections of Tor Browser. |
| Voice input and sharing | Android passes the requested information to your chosen voice or sharing app. |

## Control your data

- **Settings → Privacy** clears normal browsing data. Close open tabs as well to prevent active sites from writing fresh data. Manage saved passwords, bookmarks, account records and downloaded files separately.
- **Settings → Back up & restore** can export names, email addresses, bookmarks, preferences, site choices and optionally history to a readable file. It excludes passwords and signed-in sessions. Store backups privately.
- A password CSV export is readable by anyone with access to the file.
- App installations require Android approval. After an update you can revoke the permission to install unknown apps for Cookies in Android Settings.
