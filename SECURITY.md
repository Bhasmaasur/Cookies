# Reporting a security concern

Use the repository’s **Security → Report a vulnerability** button if available.
If it is missing, open a public issue requesting a private contact method.
Keep sensitive details out of that issue. Never post sign-in information,
private pages, full crash reports, exported data or signing material.

Include the Cookies version, phone model, Android version, System WebView
version and a short description of the impact in the private report.

## Checking a build

Download the APK from [Cookies Releases](https://github.com/Bhasmaasur/Cookies/releases). A release marked **Pre-release** is for testing. The in-app updater only offers stable versions. For the signed 1.22.0 pre-release, see the [release record](docs/RELEASE.md#verification).

Cookies 1.23.0 starts a separate stable app with ID `io.github.bhasmaasur.cookies.browser`. Its [signing certificate](signing/Cookies.crt) has SHA-256 fingerprint `90d26088edaddf6205ee6da6872a5f33b9b21160ca7eb637a613efe366d65d2c`. The 1.22.0 test app used `io.github.bhasmaasur.cookies` and its own certificate. [Keep the test app while moving bookmarks](docs/MIGRATION.md). A signature mismatch during a later update is a reason to stop and verify the file.

To check version 1.22.0 on a computer, download the [APK](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk) and [SHA256SUMS.txt](https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/SHA256SUMS.txt) into the same folder. On Linux with Android SDK Build Tools on your path, run the following commands.

```sh
sha256sum --check --ignore-missing SHA256SUMS.txt
apksigner verify --verbose --print-certs Cookies-1.22.0.apk
```

Look for `Cookies-1.22.0.apk: OK` and successful signature verification. Compare the signer’s SHA-256 certificate digest with a trusted copy of the [test certificate](https://github.com/Bhasmaasur/Cookies/blob/v1.22.0/signing/Cookies.crt). The file checksum changes between builds. The signer fingerprint for this release line is

```text
18318b8b8cd891c804bfb86f412c9cf7aed04b509d6f04c3d6a4f88daf20bc1d
```

The browser relies on Android System WebView. Keep both Android and WebView
updated. Browsing protections reduce exposure but cannot guarantee a site is safe.
Private browsing separates WebView storage. Explicit downloads, exports, bookmarks
and Android clipboard contents can remain after a private session ends.
