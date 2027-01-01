# Third-party components in Cookies 2.2.0

The [signed APK and matching project](../docs/RELEASE.md#verification) use the versions below. The application ZIP contains the Cookies project. Its [Gradle configuration](../app/build.gradle.kts) also pulls in dependencies from upstream projects.

## Media and native components

| Component | Version | Source, build notes and licences |
| --- | --- | --- |
| yt-dlp | 2026.12.12 | [Release](https://github.com/yt-dlp/yt-dlp/releases/tag/2026.12.12) · [Source](https://github.com/yt-dlp/yt-dlp/tree/2026.12.12) · [Unlicense](https://github.com/yt-dlp/yt-dlp/blob/2026.12.12/LICENSE). The bundled zipimport executable also includes [Meriyah (ISC)](https://github.com/meriyah/meriyah/blob/main/LICENSE.md) and [astring (MIT)](https://github.com/davidbonnet/astring/blob/main/LICENSE). Texts: [yt-dlp](yt-dlp-UNLICENSE.txt), [Meriyah](meriyah-ISC.txt), [astring](astring-MIT.txt). [Build it from source](../tools/build-ytdlp.sh). |
| youtubedl-android | 0.18.1 | [Library module](https://github.com/yausername/youtubedl-android/tree/0.18.1), for the Python and QuickJS programs in its package · [Python build](https://github.com/yausername/youtubedl-android/blob/0.18.1/BUILD_PYTHON.md). Its own code (GPL v3) isn’t in this edition. |
| FFmpeg and FFprobe | 7.1.6 | [Source](https://github.com/FFmpeg/FFmpeg/tree/n7.1.6), with [one change](../tools/ffmpeg-certificates.patch). Built by [build-ffmpeg.sh](../tools/build-ffmpeg.sh), which names the exact source of every part. GPL version 3 or later. |
| In FFmpeg | | [OpenSSL 3.5.10](https://github.com/openssl/openssl/tree/openssl-3.5.10) · [libxml2 2.15.4](https://github.com/GNOME/libxml2/tree/v2.15.4) · [dav1d 1.6.0](https://github.com/videolan/dav1d/tree/1.6.0) · [libvpx 1.17.0](https://github.com/webmproject/libvpx/tree/v1.17.0) · [Opus 1.6.1](https://github.com/xiph/opus/tree/v1.6.1) · [x264](https://code.videolan.org/videolan/x264/-/tree/b35605ace3ddf7c1a5d67a2eb553f034aef41d55) · [LAME 3.100](https://lame.sourceforge.io). Texts: [Apache 2.0](APACHE-2.0.txt) for OpenSSL, [the others](FFmpeg-parts-NOTICES.txt). |
| CPython | 3.12.11 | [CPython source and PSF licence](https://github.com/python/cpython/tree/v3.12.11) · [Text](CPython-PSF.txt) |
| QuickJS | 2025-04-26 | [QuickJS source and MIT licence](https://github.com/bellard/quickjs/tree/19abf1888db5884a5758036ff6e7fa2b340acedc) · [Text](QuickJS-MIT.txt) |
| Guardian Project tor-android | 0.4.9.18.1, Tor 0.4.9.18 | [Source, patches and build scripts](https://github.com/guardianproject/tor-android/tree/0.4.9.18.1) · [Component notices](https://github.com/guardianproject/tor-android/blob/0.4.9.18.1/LICENSE) · [Text](tor-android-NOTICES.txt) |
| AndroidX Graphics Path | 1.0.1 | [AndroidX graphics source](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/graphics/graphics-path/) · [Source JAR](https://dl.google.com/dl/android/maven2/androidx/graphics/graphics-path/1.0.1/graphics-path-1.0.1-sources.jar) |

For both ARM architectures, the Python and QuickJS files in the APK match the binaries under the [library](https://github.com/yausername/youtubedl-android/tree/0.18.1/library/src/main/jniLibs) directory of youtubedl-android 0.18.1. The FFmpeg files are the ones in [jniLibs](../app/src/main/jniLibs), with the checksums in [ffmpeg.sha256](../tools/ffmpeg.sha256). The SHA-256 checksum of `app/src/main/res/raw/ytdlp` matches the upstream zipimport release file.

```text
64dc23fcd1838b1c085d20b4e60c63add7d8847f93348f58f28dc91ddf9a07cf
```

The page-link feature follows what VRKA Android (https://github.com/MaverickRox/VRKA-Android,
GPL-3.0) does. No VRKA source code was copied.

## Filter lists

| Lists | License | Source |
|---|---|---|
| uBlock filters, Badware risks, Privacy, Quick fixes, Unbreak, Cookie Notices, Annoyances (`app/src/main/assets/filters/ubo-*.txt`) | GPL-3.0 | https://github.com/uBlockOrigin/uAssets (prebuilt copies from https://github.com/uBlockOrigin/uAssetsCDN) |
| EasyList, EasyPrivacy, EasyList – Cookie Notices | CC BY-SA 3.0 / GPL-3.0 (dual) | https://easylist.to |
| Threat Intelligence Feeds, mini (`app/src/main/assets/filters/threats.txt`) | GPL-3.0 | https://github.com/hagezi/dns-blocklists |
| HaGeZi Multi PRO and native tracker lists (`app/src/main/assets/filters/hagezi-*.txt`) | GPL-3.0 | https://github.com/hagezi/dns-blocklists |
| Peter Lowe’s blocklist (`app/src/main/assets/filters/peter-lowe.txt`) | [McRae General Public License 4.r53](https://pgl.yoyo.org/license/), non-commercial | https://pgl.yoyo.org/adservers/ |
| Links without tracking codes, trackers' redirects, sites that may use the local network, and sites that need exact pictures (`app/src/main/assets/filters/brave-*`), from Brave's adblock-lists | [MPL-2.0](MPL-2.0.txt) | https://github.com/brave/adblock-lists |
| Public Suffix List, the entries added since OkHttp's copy (`app/src/main/resources/cookies/suffixes.txt`) | [MPL-2.0](MPL-2.0.txt) | https://publicsuffix.org |

| "Open in app" banners, AI suggestions, chat bubbles (`topic-app-banners.txt`, `topic-ai.txt`, `topic-chat.txt` in the same folder), from EasyList's sources | CC BY-SA 3.0 / GPL-3.0 (dual) | https://github.com/easylist/easylist |
| YouTube Shorts and suggestions (`topic-yt-shorts.txt`, `topic-yt-suggestions.txt` in the same folder), from Brave's adblock-lists | [MPL-2.0](MPL-2.0.txt) | https://github.com/brave/adblock-lists |

The other lists under **Settings → Shields → More filters** aren't part of the app. Cookies fetches one from its makers' address when it's on.

## Parts that run on web pages

| Part | License | Source |
|---|---|---|
| uBlock Origin's scriptlets (`app/src/main/assets/scriptlets/ubo.json`, packed by `tools/scriptlets/make.mjs`), Copyright (C) Raymond Hill | GPL-3.0-or-later | https://github.com/gorhill/uBlock/tree/72e9dff4a370fbc93f1499a1d88496dc02de7bbb/src/js/resources |
| Mozilla Readability (`app/src/main/assets/reader/`, packed by `tools/reader-make.mjs`), Copyright (c) 2010 Arc90 Inc | [Apache-2.0](APACHE-2.0.txt) | https://github.com/mozilla/readability |

The procedural-filter runner in `shields/PageScripts.kt` was written for Cookies from uBlock Origin's public documentation.

## Search engine logos

`app/src/main/res/drawable-nodpi/engine_*.png` are rendered from CC0-1.0 SVGs: DuckDuckGo, Brave,
Google, Bing and YouTube from the Iconify "logos" set (npm `@iconify-json/logos`), Ecosia and Startpage
from Simple Icons. Reddit is from the Iconify "logos" set; the Tor onion (Ahmia) and the Internet
Archive building are Simple Icons glyphs on a plain circle; Yandex and Marginalia are drawn as
letter marks. The logos themselves are trademarks of their owners, shown only to name each
search engine.

## Additional notices and release review

- The bundled HaGeZi Multi PRO and native tracking lists are from [HaGeZi DNS blocklists](https://github.com/hagezi/dns-blocklists). Keep the list headers and upstream license with redistributed data.
- The bundled Peter Lowe hosts list retains its [source](https://pgl.yoyo.org/adservers/) and [hostname inclusion policy](https://pgl.yoyo.org/adservers/policy.php). Its author’s [license](https://pgl.yoyo.org/license/) allows any use except making money from it, so it is not a free software license. It applies to that list only. Get the author’s permission or leave the list out before selling Cookies or distributing it commercially.
- The user interface includes [Inter](Inter_OFL.txt), icons from [Lucide](Lucide_ISC.txt), [Source Serif 4](Source_Serif_4_OFL.txt) and [Backdrop](backdrop-APACHE-2.0.txt).
- The project also uses [AndroidX and Compose](https://android.googlesource.com/platform/frameworks/support/), [Kotlin](https://github.com/JetBrains/kotlin), [coroutines](https://github.com/Kotlin/kotlinx.coroutines/tree/1.9.0) and [OkHttp](https://github.com/square/okhttp). They use the [Apache License 2.0](APACHE-2.0.txt). Keep the applicable notices with redistributed copies.
- The Google Play edition also contains Google's [Play In-App Update library](https://developer.android.com/guide/playcore/in-app-updates) 2.1.0 and the Google Play services parts it needs. It isn't free software: the [Play Core Software Development Kit Terms of Service](https://developer.android.com/guide/playcore#license) apply. The GitHub and F-Droid editions don't contain it.
- The offline signing helper uses the Android Open Source Project’s [apksig](https://android.googlesource.com/platform/tools/apksig/) under [Apache 2.0](APACHE-2.0.txt). It runs on the owner’s computer.
- Cookies itself is licensed under [GPL version 3](../LICENSE). The same text covers the GPL components. For redistribution, check the complete set of transitive libraries, corresponding source archives, build scripts, patches and notices. The upstream references above identify components but do not certify a complete licence review. A ZIP of this application alone may not cover all third-party source obligations. See [GPLv3 section 6](https://www.gnu.org/licenses/gpl-3.0.html#section6).
