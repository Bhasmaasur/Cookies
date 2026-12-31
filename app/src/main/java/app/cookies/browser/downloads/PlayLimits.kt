package app.cookies.browser.downloads

import app.cookies.browser.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The Google Play edition doesn't download from YouTube: Play's rules don't allow apps that help save
 * other people's videos without permission. Other sites work as before, and the GitHub and F-Droid
 * editions are unchanged.
 */
object PlayLimits {
    const val YOUTUBE_MESSAGE = "Downloads from YouTube aren’t available in the Google Play version of Cookies"

    /** Given to yt-dlp, so it skips whatever its YouTube readers handle, even when a link only leads there. */
    const val YOUTUBE_FILTER = "extractor_key!~=(?i)^youtube"

    fun blocks(url: String, play: Boolean = BuildConfig.PLAY_BUILD): Boolean = play && isYouTube(url)

    /** [key] is yt-dlp's name for the reader it used ("Youtube", "YoutubeTab" and so on). */
    fun blocksReader(key: String?, play: Boolean = BuildConfig.PLAY_BUILD): Boolean =
        play && key?.startsWith("youtube", ignoreCase = true) == true

    internal fun isYouTube(url: String): Boolean {
        val link = url.trim()
        // yt-dlp's own shortcuts: "ytsearch5:cats", ":ytfav", ":ytwatchlater" and the like.
        if (SHORTCUT.containsMatchIn(link)) return true
        val host = (link.toHttpUrlOrNull() ?: "https://$link".toHttpUrlOrNull())?.host?.lowercase() ?: return false
        return HOSTS.any { host == it || host.endsWith(".$it") }
    }

    private val SHORTCUT = Regex("""^(ytsearch\w*:|:yt|youtube:)""", RegexOption.IGNORE_CASE)
    private val HOSTS = listOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com", "youtubekids.com", "googlevideo.com", "youtube.googleapis.com",
    )
}
