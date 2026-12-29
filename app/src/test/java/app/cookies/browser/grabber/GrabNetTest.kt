package app.cookies.browser.grabber

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Two local servers stand in for a site (127.0.0.1) and one it redirects to ("localhost"). */
class GrabNetTest {
    private val site = MockWebServer()
    private val other = MockWebServer()
    private val net = GrabNet(OkHttpClient(), { url -> if ("127.0.0.1" in url) "session=secret" else null })

    @Before fun start() { site.start(); other.start() }
    @After fun stop() { site.shutdown(); other.shutdown() }

    private fun at(s: MockWebServer, path: String, host: String = "127.0.0.1") = "http://$host:${s.port}$path"

    @Test fun cookiesStayWithTheirSite() = runBlocking {
        site.enqueue(MockResponse().setResponseCode(302).setHeader("Location", at(other, "/take", "localhost")))
        other.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-0/4096").setBody("x"))
        assertEquals(4096L, net.size(at(site, "/photo.mp4"), at(site, "/"), "UA"))
        assertEquals("the site itself gets them", "session=secret", site.takeRequest().getHeader("Cookie"))
        assertNull("where it sends you doesn't", other.takeRequest().getHeader("Cookie"))
    }

    @Test fun readsAStreamAndItsLengthAfterARedirect() = runBlocking {
        site.enqueue(MockResponse().setResponseCode(302).setHeader("Location", at(other, "/hls/main.m3u8", "localhost")))
        other.enqueue(MockResponse().setBody("#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",URI=\"a/s.m3u8\"\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=1280x720,AUDIO=\"a\"\nv/p.m3u8\n"))
        other.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:6,\n1.m4s\n#EXTINF:4,\n2.m4s\n#EXT-X-ENDLIST\n"))
        val info = net.stream(at(site, "/watch.m3u8"), null, "UA")!!
        assertEquals(720, info.qualities.single().lines)
        assertEquals(10.0, info.seconds, 0.0)
        assertEquals(1_000_000L, info.bytesOf(info.qualities.single()))
        // Named relative to where the playlist really is.
        assertEquals(at(other, "/hls/v/p.m3u8", "localhost"), info.qualities.single().uri)
        assertEquals("/hls/main.m3u8", other.takeRequest().path)
        assertEquals("/hls/v/p.m3u8", other.takeRequest().path)
        assertEquals("asked once, remembered after", info, net.stream(at(site, "/watch.m3u8"), null, "UA"))
    }

    @Test fun aPageThatIsntAPlaylistIsNotAStream() = runBlocking {
        site.enqueue(MockResponse().setBody("<html>Sign in</html>"))
        assertNull(net.stream(at(site, "/x.m3u8"), null, "UA"))
    }

    /** Without a connection for a moment: nothing was learnt about the files, and they're asked for again. */
    @Test fun aLostConnectionIsNotTheLastWord() = runBlocking {
        val gone = MockWebServer().apply { start() }
        val port = gone.port
        gone.shutdown()
        val film = "http://127.0.0.1:$port/film.mp4"
        val live = "http://127.0.0.1:$port/film.m3u8"
        assertNull(net.size(film, null, "UA"))
        assertNull(net.cachedSize(film))
        assertNull(net.stream(live, null, "UA"))
        val back = MockWebServer().apply { start(port) }
        try {
            assertNull("not at once: a page can have hundreds", net.size(film, null, "UA"))
            assertEquals(0, back.requestCount)
            Thread.sleep(GrabNet.LOST_MS + 100)
            back.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-0/4096").setBody("x"))
            assertEquals(4096L, net.size(film, null, "UA"))
            back.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:6,\n1.ts\n#EXTINF:4,\n2.ts\n#EXT-X-ENDLIST\n"))
            back.enqueue(MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-0/1000").setBody("x"))
            assertEquals(10.0, net.stream(live, null, "UA")!!.seconds, 0.0)
            // What the site itself says no to stays so.
            back.enqueue(MockResponse().setResponseCode(404)); back.enqueue(MockResponse().setResponseCode(404))
            val no = "http://127.0.0.1:$port/none.mp4"
            assertNull(net.size(no, null, "UA"))
            val asked = back.requestCount
            Thread.sleep(50)
            assertNull(net.size(no, null, "UA"))
            assertEquals(asked, back.requestCount)
        } finally { back.shutdown() }
    }
}
