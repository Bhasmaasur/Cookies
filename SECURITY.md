# Reporting a security concern

Use the repository’s **Security → Report a vulnerability** button if available.
If it is missing, open a public issue requesting a private contact method.
Keep sensitive details out of that issue. Never post sign-in information,
private pages, full crash reports, exported data or signing material.

Include the Cookies version, phone model, Android version, System WebView
version and a short description of the impact in the private report.

## Checking a build

Download the APK from [Cookies Releases](https://github.com/Bhasmaasur/Cookies/releases). A release marked **Pre-release** is for testing. The in-app updater only offers stable versions. For the stable 1.30.0 release, see the [release record](docs/RELEASE.md#verification).

Cookies 1.30.0 uses Android ID `io.github.bhasmaasur.cookies.browser`. The older test app used `io.github.bhasmaasur.cookies` and a [different certificate](https://github.com/Bhasmaasur/Cookies/blob/v1.22.0/signing/Cookies.crt). [Keep the test app while moving bookmarks](docs/MIGRATION.md). Android reports a signature conflict if you install 1.30.0 over 1.29.0 or older, because the key changed. [Move your data first](docs/MIGRATION.md#from-129-or-older). If a later update reports a conflict, stop and check the file.

To check version 1.30.0 on a computer, download the [APK](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/Cookies-1.30.0.apk) and [SHA256SUMS.txt](https://github.com/Bhasmaasur/Cookies/releases/download/v1.30.0/SHA256SUMS.txt) into the same folder. On Linux with Android SDK Build Tools on your path, run the following commands.

```sh
sha256sum --check --ignore-missing SHA256SUMS.txt
apksigner verify --verbose --print-certs Cookies-1.30.0.apk
```

Look for `Cookies-1.30.0.apk: OK` and successful signature verification. Compare the signer’s SHA-256 certificate digest with a trusted copy of the [stable certificate](signing/Cookies.crt). The file checksum changes between builds. The signer fingerprint for 1.30.0 and later is

```text
cc11baf7b7f495e896a51154ac1bf9566515aaaa6a268abb4ff8a22895cabda8
```

Versions 1.23.0 to 1.29.0 used an older key, which was lost. Their signer fingerprint is

```text
90d26088edaddf6205ee6da6872a5f33b9b21160ca7eb637a613efe366d65d2c
```

Treat a file that claims to be 1.30.0 or newer with the old fingerprint, or any other, as fake.

The browser relies on Android System WebView. Keep both Android and WebView
updated. Browsing protections reduce exposure but cannot guarantee a site is safe.
Private browsing separates WebView storage. Explicit downloads, exports, bookmarks
and Android clipboard contents can remain after a private session ends.
