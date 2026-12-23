# Reporting a security concern

Use the repository’s **Security → Report a vulnerability** button if available.
If it is missing, open a public issue requesting a private contact method.
Keep sensitive details out of that issue. Never post sign-in information,
private pages, full crash reports, exported data or signing material.

Include the Cookies version, phone model, Android version, System WebView
version and a short description of the impact in the private report.

## Checking a build

Use a stable APK from the project’s Releases page. The Android ID for this release line
is `io.github.bhasmaasur.cookies`. Compare the signing certificate with a trusted
copy of [the public certificate](signing/Cookies.crt). The APK checksum changes
with each version. The signing certificate fingerprint stays the same.

```text
18318b8b8cd891c804bfb86f412c9cf7aed04b509d6f04c3d6a4f88daf20bc1d
```

The browser relies on Android System WebView. Keep both Android and WebView
updated. Browsing protections reduce exposure but cannot guarantee a site is safe.
Private browsing separates WebView storage. Explicit downloads, exports, bookmarks
and Android clipboard contents can remain after a private session ends.
