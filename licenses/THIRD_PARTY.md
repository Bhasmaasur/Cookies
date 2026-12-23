# Third-party components for page-link downloads

| Component | Version | License | Source |
|---|---|---|---|
| yt-dlp | 2026.12.12 (`app/src/main/res/raw/ytdlp`, official release, SHA-256 64dc23fcd1838b1c085d20b4e60c63add7d8847f93348f58f28dc91ddf9a07cf) | The Unlicense | https://github.com/yt-dlp/yt-dlp |
| youtubedl-android `library` + `common` (with CPython, PSF-2.0, and QuickJS, MIT) | 0.18.1 | GPL-3.0 | https://github.com/yausername/youtubedl-android , https://github.com/junkfood02/youtubedl-android |
| youtubedl-android `ffmpeg` (FFmpeg 7.1.1 and codec libraries) | 0.18.1 | GPL-3.0-or-later (FFmpeg built with --enable-gpl --enable-version3) | https://ffmpeg.org/releases/ , https://github.com/termux/termux-packages |

The project distributes its source alongside the APK. Review linked components and the release checklist below before distributing binaries.

The page-link feature follows what VRKA Android (https://github.com/MaverickRox/VRKA-Android,
GPL-3.0) does; no VRKA source code was copied.

# Filter lists

| Lists | License | Source |
|---|---|---|
| uBlock filters, Badware risks, Privacy, Quick fixes, Unbreak, Cookie Notices, Annoyances (`app/src/main/assets/filters/ubo-*.txt`) | GPL-3.0 | https://github.com/uBlockOrigin/uAssets (prebuilt copies from https://github.com/uBlockOrigin/uAssetsCDN) |
| EasyList, EasyPrivacy | CC BY-SA 3.0 / GPL-3.0 (dual) | https://easylist.to |
| Threat Intelligence Feeds, mini (`app/src/main/assets/filters/threats.txt`) | GPL-3.0 | https://github.com/hagezi/dns-blocklists |
| Public Suffix List, the entries added since OkHttp's copy (`app/src/main/resources/cookies/suffixes.txt`) | MPL-2.0 | https://publicsuffix.org |

The scriptlets and the procedural-filter runner in `shields/Scriptlets.kt` and
`shields/PageScripts.kt` were written for Cookies from uBlock Origin's public documentation; no
uBlock Origin source code was copied.

# Search engine logos

`app/src/main/res/drawable-nodpi/engine_*.png` are rendered from CC0-1.0 SVGs: DuckDuckGo, Brave,
Google and Bing from the Iconify "logos" set (npm `@iconify-json/logos`), Ecosia and Startpage
from Simple Icons. Reddit is from the Iconify "logos" set; the Tor onion (Ahmia) and the Internet
Archive building are Simple Icons glyphs on a plain circle; Yandex and Marginalia are drawn as
letter marks. The logos themselves are trademarks of their owners, shown only to name each
search engine.

# Additional notices and release review

- The bundled HaGeZi Multi PRO and native tracking lists are from [HaGeZi DNS blocklists](https://github.com/hagezi/dns-blocklists). Keep the list headers and upstream license with redistributed data.
- The bundled Peter Lowe hosts list links to its [source and usage policy](https://pgl.yoyo.org/adservers/policy.php). Check distribution permissions for the intended use before release.
- The app uses Guardian Project’s [tor-android](https://github.com/guardianproject/tor-android) and Tor, AndroidX and Compose, Kotlin and coroutines, OkHttp, and the bundled Backdrop code. Keep each upstream notice and applicable license with distributed copies.
- The offline signing helper uses the Android Open Source Project’s [apksig](https://android.googlesource.com/platform/tools/apksig/) under [Apache 2.0](apksig-APACHE-2.0.txt). It runs on the owner’s computer.
- [GPL version 3](GPL-3.0.txt) is included for the GPL components. Before publishing, inventory the exact resolved native libraries, check their corresponding source archives, build scripts and notices, and arrange access alongside the release. A ZIP of this application alone may not cover all third-party source obligations. See [GPLv3 section 6](https://www.gnu.org/licenses/gpl-3.0.html#section6).
