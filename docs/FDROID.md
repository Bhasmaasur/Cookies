# Cookies on F-Droid

Cookies isn’t in F-Droid yet. This page lists what is ready and what is left.

## What F-Droid users get

The F-Droid version has every feature of the GitHub version. One thing works differently: checking GitHub for updates of Cookies or its video engine starts off, and Cookies asks before it does so. [F-Droid’s inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) asks for this.

F-Droid normally signs apps with its own key. Android can’t install a GitHub APK over that copy, so Cookies tells people to update in F-Droid instead. Someone moving between the two versions has to uninstall first, so they should export their bookmarks and settings.

## Ready

| Requirement | Where |
| --- | --- |
| Free software license | [LICENSE](../LICENSE) and [third-party notices](../licenses/THIRD_PARTY.md) |
| Opt-in updater | `-Pfdroid`, see the [build guide](BUILD.md#f-droid-build) |
| Opt-in engine updates | Looking for a newer yt-dlp starts off with `-Pfdroid`, and Cookies asks before it contacts GitHub |
| yt-dlp built from source | [tools/build-ytdlp.sh](../tools/build-ytdlp.sh) |
| FFmpeg built from source | [tools/build-ffmpeg.sh](../tools/build-ffmpeg.sh) |
| Store listing | [fastlane/metadata/android/en-US](../fastlane/metadata/android/en-US) |
| Draft recipe | [docs/fdroid](fdroid) |

## Left to do

1. Build a public history. F-Droid looks for about six months of public development, or proof that the app has users. The public repository began on 24 December 2026.
2. The draft recipe targets [v2.5.0](https://github.com/Bhasmaasur/Cookies/tree/v2.5.0) with version code 114. F-Droid builds and signs from the tagged source, so it needs no signed APK. For later versions, add a changelog named after the version code, up to 500 characters.
3. Replace the listing’s screenshots with ones from a real phone. The current ones come from an emulator with 2.4.2 and 2.4.5.
4. In a fork of [fdroiddata](https://gitlab.com/fdroid/fdroiddata), copy `io.github.bhasmaasur.cookies.browser.yml` to `metadata/` and the two `yt-dlp` files to `srclibs/`. Replace `v2.5.0` in `commit` with that tag’s full commit hash.
5. Open the merge request and answer the reviewers.

## Tell the reviewers

- Python, QuickJS and Tor arrive as ready-made libraries from Maven Central.
- FFmpeg is in the repository as Cookies builds it. For versions after 2.5.1, the recipe has to remove `app/src/main/jniLibs` and build it with [build-ffmpeg.sh](../tools/build-ffmpeg.sh). That step isn’t in the draft yet.
- Peter Lowe’s list isn’t free for commercial use. The recipe declares it as `NonFreeAssets`.
- Home page quotes come from ZenQuotes and start on. The recipe declares `NonFreeNet`.

When yt-dlp is updated, change its version in [THIRD_PARTY.md](../licenses/THIRD_PARTY.md), the [build workflow](../.github/workflows/android.yml) and the F-Droid recipe together.
