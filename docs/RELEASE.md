# Cookies 1.21.1 for Android

This release starts the Cookies signing line. It supports ARM phones running Android 10 and later.

**Already using 1.20.0?** Keep the old app installed. Export settings and bookmarks there, install this release as a separate app, and import your backup. Passwords and active sign-ins stay in the old copy. [Migration guide](https://github.com/Bhasmaasur/Cookies/blob/v1.21.1/docs/MIGRATION.md)

## What changed

- Security opens directly to the banking controls. The device status card is gone.
- Find future versions in **Settings → Cookies → Check for updates**. Optional daily checks alert you when a new version is available. You decide when to download and install.
- Choose **Copy clean link** to remove common tracking tags without changing the page.
- Private tabs use a separate session and stop when WebView cannot isolate it. Private searches keep normal history out of suggestions.
- Suggestions, early connections and online home quotes start off. Ordinary downloads ask for confirmation. The media engine ships with signed app releases.
- History saving waits for a short pause between changes. Clearing data invalidates earlier history reads and cached search suggestions.

## Files

- **Cookies-1.21.1.apk** installs the app.
- **Cookies-1.21.1-source.zip** contains the matching project.
- **SHA256SUMS.txt** lists the file checksums.

[Privacy guide](https://github.com/Bhasmaasur/Cookies/blob/v1.21.1/PRIVACY.md) · [Signing certificate](https://github.com/Bhasmaasur/Cookies/blob/v1.21.1/signing/Cookies.crt)
