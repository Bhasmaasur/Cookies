# Reporting a security concern

Use the repository’s **Security → Report a vulnerability** button if available.
If it is missing, open a public issue requesting a private contact method.
Keep sensitive details out of that issue. Never post sign-in information,
private pages, full crash reports, exported data or signing material.

Include the Cookies version, phone model, Android version, System WebView
version and a short description of the impact in the private report.

## Checking a build

Download the APK from [Cookies Releases](https://github.com/Bhasmaasur/Cookies/releases). A release marked **Pre-release** is for testing. The in-app updater only offers stable versions. For the signed 1.22.0 pre-release, see the [release record](docs/RELEASE.md#verification).

The Android app ID is `io.github.bhasmaasur.cookies`. Android checks the signing identity when updating an installed copy. If Android reports a conflict or a signature mismatch, stop and check which version you have before removing any apps. [Moving from 1.20.0](docs/MIGRATION.md) requires a separate installation.

To check version 1.22.0 on a computer, download the [APK](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) and [SHA256SUMS.txt](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/SHA256SUMS.txt) into the same folder. On Linux with Android SDK Build Tools on your path, run the following commands.

```sh
sha256sum --check --ignore-missing SHA256SUMS.txt
apksigner verify --verbose --print-certs Cookies-1.22.0.apk
```

Look for `Cookies-1.22.0.apk: OK` and successful signature verification. Compare the signer’s SHA-256 certificate digest with a trusted copy of the [public certificate](signing/Cookies.crt). The file checksum changes between builds. The signer fingerprint for this release line is

```text
18318b8b8cd891c804bfb86f412c9cf7aed04b509d6f04c3d6a4f88daf20bc1d
```

The browser relies on Android System WebView. Keep both Android and WebView
updated. Browsing protections reduce exposure but cannot guarantee a site is safe.
Private browsing separates WebView storage. Explicit downloads, exports, bookmarks
and Android clipboard contents can remain after a private session ends.
