package app.cookies.browser.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What's chosen in "Download from a link" reads back in one line, and becomes the right download. */
class LinkFormTest {
    @Test fun theReadoutSaysWhatWillBeSaved() {
        val f = LinkForm()
        assertEquals("Video · Best available · 60 FPS off", f.readout())
        assertEquals("", f.extras())
        assertEquals("v:best", f.spec)
        f.lines = 1080; f.prefer60 = true
        assertEquals("Video · 1080p · 60 FPS on", f.readout())
        assertEquals("v:1080", f.spec)
        f.audio = true
        assertEquals("Audio · MP3 · 320 kbps", f.readout())
        assertEquals("a:mp3", f.spec)
        assertEquals(320, f.options.bitrate)
        assertFalse("a video's choice says nothing about sound", f.options.prefer60)
        f.format = "opus"
        assertEquals("Audio · Opus · original quality", f.readout())
        assertEquals(0, f.options.bitrate)
        f.playlist = true; f.first = "2"; f.last = "10"; f.subtitles = true; f.start = "1:00"; f.cut = true; f.cover = true; f.referer = "https://a.example/"
        assertEquals("Playlist 2–10 · Subtitles · Trimmed · Segments cut out · Cover picture · Custom headers", f.extras())
        assertEquals(2..10, f.range)
        f.format = "wav"
        assertFalse("WAV has no room for a picture", f.options.cover)
    }

    @Test fun mistakesAreSaidBeforeAnythingIsQueued() {
        val f = LinkForm()
        assertNull(f.problem(torOn = false))
        f.playlist = true; f.first = "5"; f.last = "2"
        assertEquals("The last playlist item comes before the first", f.problem(false))
        f.first = "0"
        assertEquals("Count playlist items from 1", f.problem(false))
        f.first = ""; f.last = ""
        assertNull(f.range)
        f.end = "1:99"
        assertNotNull(f.problem(false))
        f.playlist = false; f.end = "1:30"
        assertNull(f.problem(false))
        assertNotNull(f.problem(torOn = true))
    }

    @Test fun oneVideoOrTheWholePlaylist() {
        val both = "https://www.youtube.com/watch?v=abc123&list=PLxyz&index=4"
        assertTrue(LinkTarget.videoInList(both))
        assertEquals("https://www.youtube.com/watch?v=abc123", LinkTarget.of(both, wholeList = false))
        assertEquals("https://www.youtube.com/playlist?list=PLxyz", LinkTarget.of(both, wholeList = true))
        assertTrue(LinkTarget.videoInList("https://youtu.be/abc123?list=PLxyz"))
        assertFalse(LinkTarget.videoInList("https://www.youtube.com/playlist?list=PLxyz"))
        assertFalse("only on YouTube itself", LinkTarget.videoInList("https://youtube.com.example.org/watch?v=a&list=PLxyz"))
        assertTrue(LinkTarget.looksLikeList("https://www.youtube.com/playlist?list=PLxyz"))
        assertTrue(LinkTarget.looksLikeList("https://www.youtube.com/@someone/videos"))
        assertTrue(LinkTarget.looksLikeList("https://soundcloud.com/a/sets/b"))
        assertFalse(LinkTarget.looksLikeList(both))
        assertFalse(LinkTarget.looksLikeList("https://x.com/a/status/1"))
        assertEquals("https://x.com/a/status/1?s=20", LinkTarget.of("https://x.com/a/status/1?s=20", true))
    }
}
