package app.cookies.browser.downloads

import app.cookies.browser.ui.isPlainFileLink
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteEngineTest {
    @Test fun readsProgressLines() {
        val p = SiteEngine.parseProgress("[download]  42.0% of ~ 12.00MiB at  3.00MiB/s ETA 00:05 (frag 3/40)")!!
        assertEquals(0.42f, p.percent, 0.001f)
        assertEquals(12L * 1024 * 1024, p.totalBytes)
        assertEquals(3L * 1024 * 1024, p.speed)
        val q = SiteEngine.parseProgress("[download] 100% of   512.50KiB in 00:00:01 at 400.00KiB/s")!!
        assertEquals(1f, q.percent, 0.001f)
        assertEquals(524800L, q.totalBytes)
        assertNull(SiteEngine.parseProgress("[youtube] abc: Downloading webpage"))
        assertTrue(SiteEngine.isPostProcessing("[Merger] Merging formats into \"a.mp4\""))
        assertTrue(SiteEngine.isNewFile("[download] Destination: /x/a.f137.mp4"))
    }

    @Test fun xAnimationWithoutDimensionsOffersGifAndOriginalVideo() {
        val media = "https://video.twimg.com/tweet_video/abc123.mp4?tag=12"
        val url = "https://x.com/example/status/123456?s=19"
        val info = SiteEngine.parseInfo(JSONObject("""{"title":"Loop","url":"$media","formats":[{"url":"$media","ext":"mp4"}]}"""), url)
        assertEquals(listOf(media), info.animationUrls)
        assertTrue(info.video.isNotEmpty())
        assertTrue(info.audio.isEmpty())
        assertTrue(SiteEngine.xPost(url))
        assertFalse(SiteEngine.xPost(url.replace("x.com", "x.com.example.org")))
        assertFalse(SiteEngine.xAnimation(media.replace("twimg.com", "twimg.com.example.org")))
        assertFalse(SiteEngine.xAnimation(media.replace("tweet_video", "ext_tw_video")))
        assertEquals("image/gif", SiteEngine.mimeFor("loop.gif"))
        val args = SiteEngine.formatArgs(SiteEngine.GIF).toMap()
        assertEquals("gif", args["--recode-video"])
        assertTrue(args["--postprocessor-args"]!!.endsWith("-loop 0"))
    }

    @Test fun gifOutputMustBeComplete() {
        val file = java.io.File.createTempFile("loop", ".gif")
        try {
            file.writeText("0000ftypmp420000;")
            assertFalse(SiteEngine.validGif(file))
            file.writeText("GIF89a00000000")
            assertFalse(SiteEngine.validGif(file))
            file.writeBytes(java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH/C05FVFNDQVBFMi4wAwEAAAAh+QQACgAAACwAAAAAAQABAAACAkQBACH5BAAKAAAALAAAAAABAAEAAAICTAEAOw=="))
            assertTrue(SiteEngine.validGif(file))
        } finally { file.delete() }
    }

    @Test fun buildsFormatOptions() {
        val v = SiteEngine.formatArgs("v:720").toMap()
        assertEquals("bv*+ba/b", v["-f"])
        assertEquals("up to 720p by the short side, so upright videos count the same", "res:720,fps,vcodec:h264,acodec:aac", v["-S"])
        assertEquals("mp4", v["--merge-output-format"])
        assertEquals("res,fps,vcodec:h264,acodec:aac", SiteEngine.formatArgs("v:best").toMap()["-S"])
        assertEquals("bv*[fps>=50]+ba/b[fps>=50]/bv*+ba/b", SiteEngine.formatArgs("v:1080", SiteOptions(prefer60 = true)).toMap()["-f"])
        assertEquals("192K", SiteEngine.formatArgs("a:mp3", SiteOptions(bitrate = 192)).toMap()["--audio-quality"])
        assertEquals("no bitrate but the ones offered", "0", SiteEngine.formatArgs("a:mp3", SiteOptions(bitrate = 7)).toMap()["--audio-quality"])
        assertEquals("wav", SiteEngine.formatArgs("a:wav").toMap()["--audio-format"])
        assertEquals("audio/wav", SiteEngine.mimeFor("a.wav"))
        val a = SiteEngine.formatArgs("a:mp3").toMap()
        assertTrue(a.containsKey("-x"))
        assertEquals("mp3", a["--audio-format"])
        assertEquals("720p", SiteEngine.labelFor("v:720"))
        assertEquals("MP3 audio", SiteEngine.labelFor("a:mp3"))
    }

    @Test fun readsVideoInfo() {
        val json = JSONObject(
            """{"title":"Clip","extractor_key":"Youtube","uploader":"Someone","duration":100,"thumbnail":"https://i.ytimg.com/x.jpg",
            "formats":[
              {"format_id":"sb0","protocol":"mhtml","vcodec":"none","acodec":"none"},
              {"format_id":"140","ext":"m4a","vcodec":"none","acodec":"mp4a.40.2","tbr":128,"filesize":1600000},
              {"format_id":"251","ext":"webm","vcodec":"none","acodec":"opus","tbr":140,"filesize":1500000},
              {"format_id":"136","ext":"mp4","vcodec":"avc1","acodec":"none","height":720,"tbr":1500,"filesize":18000000},
              {"format_id":"137","ext":"mp4","vcodec":"avc1","acodec":"none","height":1080,"tbr":3000,"filesize":36000000},
              {"format_id":"18","ext":"mp4","vcodec":"avc1","acodec":"mp4a","height":360,"tbr":500}
            ]}"""
        )
        val info = SiteEngine.parseInfo(json, "https://youtu.be/x")
        assertEquals("Clip", info.title)
        assertEquals("Youtube", info.site)
        assertFalse(info.isPlaylist)
        assertEquals(listOf("v:best", "v:720", "v:360"), info.video.map { it.spec })
        assertEquals("1080p", info.video[0].detail)
        assertEquals(36000000L + 1500000L, info.video[0].bytes) // best video + best audio (opus, higher tbr)
        assertEquals(18000000L + 1500000L, info.video[1].bytes)
        assertEquals(500L * 125 * 100, info.video[2].bytes) // estimated from bitrate, already has sound
        assertEquals(1600000L, info.audio.first { it.spec == "a:m4a" }.bytes)
    }

    @Test fun knowsEveryQualitysSizeAndUprightVideos() {
        fun format(w: Int, h: Int, bytes: Long) = """{"ext":"mp4","vcodec":"avc1","acodec":"mp4a","width":$w,"height":$h,"tbr":${h / 2},"filesize":$bytes}"""
        val short = SiteEngine.parseInfo(JSONObject("""{"title":"Short","duration":20,"formats":[${format(1080, 1920, 9000000)},${format(720, 1280, 4000000)},${format(360, 640, 1000000)}]}"""), "https://youtube.com/shorts/x")
        assertEquals("1080p", short.video[0].detail)
        assertEquals(listOf("v:best", "v:720", "v:360"), short.video.map { it.spec })
        assertEquals(1080, short.lines)
        assertEquals(mapOf(0 to 9000000L, 1080 to 9000000L, 720 to 4000000L, 480 to 1000000L, 360 to 1000000L), short.sizes)
        val sound = SiteEngine.parseInfo(JSONObject("""{"title":"Song","formats":[{"ext":"m4a","vcodec":"none","acodec":"mp4a","tbr":128}]}"""), "https://s.example/x")
        assertEquals(0, sound.lines)
        assertTrue(sound.sizes.isEmpty())
    }

    @Test fun readsTitlesAndCutsFromProgress() {
        assertEquals("Raga at Dawn", SiteEngine.titleIn("[download] Destination: /data/site/1/Raga at Dawn.f137.mp4"))
        assertEquals("Dr. Rao on Vol. 2", SiteEngine.titleIn("[download] Destination: /data/site/1/Dr. Rao on Vol. 2.mp4"))
        assertNull("subtitles aren't the video", SiteEngine.titleIn("[download] Destination: /data/site/1/Raga.en.vtt"))
        assertNull(SiteEngine.titleIn("[youtube] abc: Downloading webpage"))
        assertEquals(2048L * 1024, SiteEngine.cutBytes("frame=  240 fps= 60 q=28.0 size=    2048KiB time=00:00:08.00 bitrate=2097.2kbits/s speed=2x"))
        assertNull(SiteEngine.cutBytes("[download] 42.0% of 12.00MiB"))
    }

    @Test fun readsPlaylists() {
        val json = JSONObject(
            """{"_type":"playlist","title":"Mix","entries":[
              {"url":"https://www.youtube.com/watch?v=a","title":"A","thumbnails":[{"url":"https://i/a.jpg"}]},
              {"url":"https://www.youtube.com/watch?v=b","title":"B"}]}"""
        )
        val info = SiteEngine.parseInfo(json, "https://www.youtube.com/playlist?list=x")
        assertTrue(info.isPlaylist)
        assertEquals(2, info.entries.size)
        assertEquals("https://i/a.jpg", info.entries[0].thumbnail)
        assertNotNull(info.video.firstOrNull { it.spec == "v:best" })
    }

    @Test fun writesCookieFile() {
        val text = SiteEngine.netscapeCookies("www.youtube.com", "A=1; B=two=2; bad", 99)
        assertTrue(text.startsWith("# Netscape HTTP Cookie File"))
        assertTrue(text.contains(".youtube.com\tTRUE\t/\tTRUE\t99\tA\t1\n"))
        assertTrue(text.contains("\tB\ttwo=2\n"))
        assertFalse(text.contains("bad"))
    }

    /** Each goes where the browser would send it, and no further. */
    @Test fun aCookieKeepsToItsOwnServers() {
        val text = SiteEngine.netscapeCookies(listOf(
            "SID=abc=1; domain=.video.example; path=/; expires=Fri, 01 Jan 2038 00:00:00 GMT; secure; httponly",
            "own=1; domain=accounts.video.example; path=/signin; secure",
            "plain=2; path=/",
            "no value at all; domain=.video.example",
            "odd=a\tb; domain=.video.example",
        ), "accounts.video.example", 99)
        assertEquals(listOf(
            "# Netscape HTTP Cookie File",
            ".video.example\tTRUE\t/\tTRUE\t99\tSID\tabc=1",
            "accounts.video.example\tFALSE\t/signin\tTRUE\t99\town\t1",
            "accounts.video.example\tFALSE\t/\tFALSE\t99\tplain\t2",
        ), text.trim().lines())
    }

    @Test fun explainsErrors() {
        assertTrue(SiteEngine.friendlyError("ERROR: Unsupported URL: https://x").unsupported)
        assertEquals("This video is private", SiteEngine.friendlyError("ERROR: [youtube] a: Private video. Sign in").message)
        assertEquals("Requested format is not available",
            SiteEngine.friendlyError("ERROR: [youtube] abc: Requested format is not available").message)
    }

    @Test fun knowsWhenANewerEngineMayHelp() {
        for (said in listOf("ERROR: [youtube] abc: Requested format is not available", "ERROR: [youtube] abc: Unable to extract player version", ""))
            assertTrue(said, SiteEngine.friendlyError(said).engineMayHelp)
        val bot = SiteEngine.friendlyError("ERROR: [youtube] abc: Sign in to confirm you\u2019re not a bot. Use --cookies for the authentication")
        assertEquals("The site thinks this connection is a bot. Wait a while, or try another network.", bot.message)
        for (e in listOf(bot, SiteEngine.friendlyError("ERROR: [youtube] a: Private video"), SiteEngine.friendlyError("ERROR: Unsupported URL: https://x"),
            SiteEngine.friendlyError("ERROR: Unable to download webpage: timed out"), SiteEngine.friendlyError("ERROR: [youtube] a: Sign in to confirm your age")))
            assertFalse(e.message, e.engineMayHelp)
    }

    @Test fun tellsAnEngineThatCannotStartFromASiteThatFails() {
        for (said in listOf("Traceback (most recent call last):\n  File \"<frozen runpy>\"\nModuleNotFoundError: No module named 'yt_dlp'",
            "libpython.so: can't find '__main__' module in '/data/yt-dlp'", "  File \"yt-dlp\", line 2\nSyntaxError: source code cannot contain null bytes"))
            assertTrue(said, SiteEngine.cannotStart(said))
        for (said in listOf(null, "", "ERROR: [youtube] abc: Video unavailable", "Traceback (most recent call last):\nERROR: [x] y: failed"))
            assertFalse("$said", SiteEngine.cannotStart(said))
    }

    @Test fun tellsFilesFromPages() {
        assertTrue(isPlainFileLink("https://x.com/a/b.zip"))
        assertTrue(isPlainFileLink("https://x.com/v.mp4?token=1"))
        assertFalse(isPlainFileLink("https://www.youtube.com/watch?v=abc"))
        assertFalse(isPlainFileLink("https://x.com/page.html"))
        assertTrue(SiteEngine.isWatchWithList("https://www.youtube.com/watch?v=a&list=b"))
        assertFalse(SiteEngine.isWatchWithList("https://www.youtube.com/playlist?list=b"))
    }

    @Test fun describesCauseChain() {
        val e = ExceptionInInitializerError(RuntimeException("boom", InstantiationException("no constructor")))
        assertEquals("ExceptionInInitializerError ← RuntimeException: boom ← InstantiationException: no constructor", SiteEngine.describe(e))
    }
}
