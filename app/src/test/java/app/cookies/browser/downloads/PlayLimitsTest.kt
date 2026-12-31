package app.cookies.browser.downloads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Google Play edition leaves YouTube out of downloads; the other editions don't. */
class PlayLimitsTest {
    private val youtube = listOf(
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "https://m.youtube.com/shorts/abc123",
        "https://music.youtube.com/watch?v=abc",
        "https://youtu.be/dQw4w9WgXcQ",
        "youtu.be/dQw4w9WgXcQ",
        "https://www.youtube-nocookie.com/embed/abc",
        "https://rr3---sn-abc.googlevideo.com/videoplayback?id=1",
        "ytsearch5:cats",
        ":ytwatchlater",
    )
    private val others = listOf(
        "https://vimeo.com/12345",
        "https://www.instagram.com/reel/abc/",
        "https://example.com/youtube.com/video.mp4",
        "https://notyoutube.com/watch?v=1",
        "https://www.reddit.com/r/videos/",
    )

    @Test fun playBlocksYouTubeOnly() {
        youtube.forEach { assertTrue(it, PlayLimits.blocks(it, play = true)) }
        others.forEach { assertFalse(it, PlayLimits.blocks(it, play = true)) }
    }

    @Test fun otherEditionsAreUnchanged() {
        youtube.forEach { assertFalse(it, PlayLimits.blocks(it, play = false)) }
        assertFalse(PlayLimits.blocksReader("Youtube", play = false))
    }

    @Test fun readersThatLeadToYouTube() {
        listOf("Youtube", "YoutubeTab", "youtube:playlist").forEach { assertTrue(it, PlayLimits.blocksReader(it, play = true)) }
        listOf("Vimeo", "Instagram", null).forEach { assertFalse(it.toString(), PlayLimits.blocksReader(it, play = true)) }
    }
}
