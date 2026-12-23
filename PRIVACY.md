# Cookies privacy guide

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
| Suggestions and early connections | Both start on. You can turn them off in Settings. Suggestions send eligible text to the selected search engine. Early connections can contact a site before you open it. Both are disabled for private tabs and Tor. |
| WebView and blocking | WebView may use Safe Browsing and other system services. Filter updates contact GitHub and EasyList. Filtering uses local lists. |
| App updates | A manual check or opt-in daily check contacts GitHub. Web browsing cookies and history are not included. The APK is fetched only after you tap Download. Automatic checks skip private tabs and Tor. |
| Home quotes | Quotes start on. Cookies fetches them in batches from ZenQuotes and saves them on your phone. Turn them off in Customize. |
| Downloads and media | The app contacts the selected site and its media hosts. Some downloads need your existing website sign-in. The media engine is included with app releases. |
| Tor | Turning this on starts Tor connections. This app does not provide the full protections of Tor Browser. |
| Voice input and sharing | Android passes the requested information to your chosen voice or sharing app. |

## Control your data

- **Settings → Privacy** clears normal browsing data. Close open tabs as well to prevent active sites from writing fresh data. Manage saved passwords, bookmarks, account records and downloaded files separately.
- **Settings → Back up & restore** can export names, email addresses, bookmarks, preferences, site choices and optionally history to a readable file. It excludes passwords and signed-in sessions. Store backups privately.
- Crash details are stored locally for review after a failure. Review and redact anything you choose to share. A password CSV export is readable by anyone with access to the file.
- App installations require Android approval. After an update you can revoke the permission to install unknown apps for Cookies in Android Settings.
