package app.cookies.browser

import app.cookies.browser.downloads.DownloadEngine
import app.cookies.browser.downloads.DownloadJob
import app.cookies.browser.downloads.HlsParser
import app.cookies.browser.downloads.SegmentPlanner
import app.cookies.browser.downloads.UnsupportedStreamException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class DownloadEngineTest {
    private lateinit var server: MockWebServer
    private lateinit var dir: File
    private val client = OkHttpClient.Builder().readTimeout(10, TimeUnit.SECONDS).build()
    private val engine = DownloadEngine(client)
    private val data = Random(7).nextBytes(3 * 1024 * 1024 + 12345)
    private val rangeRequests = Collections.synchronizedList(mutableListOf<String>())

    private var supportRanges = true
    private var throttle = false
    /** Range requests (after the probe) that get "503 too busy", to mimic a server limiting connections. */
    private val refuseNext = java.util.concurrent.atomic.AtomicInteger(0)
    /** Whole files that break off in the middle. */
    private val breakNext = java.util.concurrent.atomic.AtomicInteger(0)
    private val files = HashMap<String, ByteArray>()
    /** A file big enough for many connections, from a server that turns away more than four at a time. */
    private val big by lazy { Random(11).nextBytes(24 * 1024 * 1024 + 321) }
    private val atOnce = java.util.concurrent.atomic.AtomicInteger(0)
    private val turnedAway = java.util.concurrent.atomic.AtomicInteger(0)

    private fun strict(range: String?, away: MockResponse): MockResponse {
        if (range == null || range == "bytes=0-0") return MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-0/${big.size}").setBody(Buffer().write(big, 0, 1))
        if (atOnce.incrementAndGet() > 4) { atOnce.decrementAndGet(); turnedAway.incrementAndGet(); return away }
        try {
            Thread.sleep(40)
            val (s, e) = range.removePrefix("bytes=").split('-').map { it.toLong() }
            val end = minOf(e, big.size - 1L)
            return MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes $s-$end/${big.size}").setBody(Buffer().write(big, s.toInt(), (end - s + 1).toInt()))
        } finally { atOnce.decrementAndGet() }
    }

    @Before fun setUp() {
        dir = Files.createTempDirectory("cookies").toFile()
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: "/"
                if (path == "/hangs-up") return strict(request.getHeader("Range"), MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AFTER_REQUEST))
                if (path == "/forbids") return strict(request.getHeader("Range"), MockResponse().setResponseCode(403))
                files[path]?.let { return MockResponse().setBody(Buffer().write(it)) }
                if (path.startsWith("/file")) {
                    val range = request.getHeader("Range")
                    if (range != null && range != "bytes=0-0" && refuseNext.getAndDecrement() > 0) return MockResponse().setResponseCode(503)
                    val resp = if (supportRanges && range != null) {
                        rangeRequests.add(range)
                        val (s, e) = range.removePrefix("bytes=").split('-').map { it.toLong() }
                        val end = minOf(e, data.size - 1L)
                        MockResponse().setResponseCode(206)
                            .setHeader("Content-Range", "bytes $s-$end/${data.size}")
                            .setHeader("Content-Disposition", "attachment; filename=\"report final.bin\"")
                            .setBody(Buffer().write(data.copyOfRange(s.toInt(), end.toInt() + 1)))
                    } else {
                        MockResponse().setBody(Buffer().write(data)).apply {
                            if (range == null && breakNext.getAndUpdate { maxOf(0, it - 1) } > 0) setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
                        }
                    }
                    if (throttle) resp.throttleBody(8 * 1024, 20, TimeUnit.MILLISECONDS)
                    return resp
                }
                return MockResponse().setResponseCode(404)
            }
        }
        server.start()
    }

    @After fun tearDown() { server.shutdown(); dir.deleteRecursively() }

    private fun job(path: String, connections: Int = 8, stream: Boolean = false) = DownloadJob(
        id = 1, url = server.url(path).toString(), headers = mapOf("User-Agent" to "test"),
        partFile = File(dir, "out.part"), workDir = File(dir, "work"), connections = connections, isStream = stream,
    )

    @Test fun multiConnectionDownloadIsByteExact() = runBlocking {
        val j = job("/file")
        engine.run(j)
        assertArrayEquals(data, j.partFile.readBytes())
        assertEquals("report final.bin", j.suggestedName)
        assertTrue("used several connections, saw ${rangeRequests.size} range requests", rangeRequests.size >= 8)
        assertEquals(1f, j.fraction(), 0.0001f)
    }

    /** From Wi-Fi to mobile data, say: the connection breaks, and this server can't go on in the middle. */
    @Test fun aBrokenConnectionStartsAFileOverThatCantBeResumed() = runBlocking {
        supportRanges = false
        breakNext.set(2)
        val j = job("/file")
        kotlinx.coroutines.withTimeout(30_000) { engine.run(j) }
        assertArrayEquals(data, j.partFile.readBytes())
        assertEquals(0, breakNext.get())
        // Unless it's too much to fetch again unasked.
        breakNext.set(1)
        val again = job("/file")
        val e = runCatching { DownloadEngine(client, startOver = { it < 1_000 }).run(again) }.exceptionOrNull()
        assertTrue("$e", e is java.io.IOException)
    }

    @Test fun backsOffWhenServerLimitsConnections() = runBlocking {
        refuseNext.set(5)
        val j = job("/file", connections = 12)
        engine.run(j)
        assertArrayEquals(data, j.partFile.readBytes())
    }

    @Test fun manyRefusalsShrinkConnectionsInsteadOfFailing() = runBlocking {
        // A server that keeps saying "too many" (like the one behind Grabber's 429s) must end with
        // fewer connections and a whole file, not a failed download.
        refuseNext.set(12)
        val j = job("/file", connections = 16)
        kotlinx.coroutines.withTimeout(20_000) { engine.run(j) }
        assertArrayEquals(data, j.partFile.readBytes())
    }

    @Test fun aServerThatHangsUpOnTooManyStillGivesTheWholeFile() = runBlocking {
        val j = job("/hangs-up", connections = 32)
        kotlinx.coroutines.withTimeout(60_000) { engine.run(j) }
        assertTrue("it did turn some away", turnedAway.get() > 0)
        assertArrayEquals(big, j.partFile.readBytes())
    }

    @Test fun aServerThatForbidsTooManyStillGivesTheWholeFile() = runBlocking {
        val j = job("/forbids", connections = 32)
        kotlinx.coroutines.withTimeout(60_000) { engine.run(j) }
        assertTrue("it did turn some away", turnedAway.get() > 0)
        assertArrayEquals(big, j.partFile.readBytes())
    }

    @Test fun aSmallFileTakesAFewConnectionsWhateverTheSetting() {
        val mb = 1024L * 1024
        assertEquals(8, DownloadEngine.connectionsFor(3 * mb, 32))
        assertEquals(20, DownloadEngine.connectionsFor(20 * mb, 32))
        assertEquals(32, DownloadEngine.connectionsFor(700 * mb, 32))
        assertEquals("never more than asked for", 4, DownloadEngine.connectionsFor(700 * mb, 4))
        assertEquals(1, DownloadEngine.connectionsFor(-1, 1))
    }

    @Test fun pauseThenResumeContinuesWhereItStopped() = runBlocking {
        throttle = true
        val j = job("/file", connections = 4)
        val running = launch(Dispatchers.IO) { engine.run(j) }
        delay(500)
        running.cancel(); j.abortConnections(); running.join()
        val partial = j.downloadedBytes()
        assertTrue("some progress before pause: $partial", partial > 0 && partial < data.size)
        rangeRequests.clear()
        throttle = false
        engine.run(j)
        assertArrayEquals(data, j.partFile.readBytes())
        // Every request after resuming starts past byte 0 unless it's the probe.
        val starts = rangeRequests.drop(1).map { it.removePrefix("bytes=").substringBefore('-').toLong() }
        assertTrue("resumed ranges should skip finished bytes", starts.none { it == 0L })
    }

    @Test fun serverWithoutRangesFallsBackToOneStream() = runBlocking {
        supportRanges = false
        val j = job("/file")
        engine.run(j)
        assertArrayEquals(data, j.partFile.readBytes())
        assertEquals(data.size.toLong(), j.totalBytes)
    }

    @Test fun savesHlsStreamFromMasterPlaylist() = runBlocking {
        val parts = (0 until 5).map { Random(it).nextBytes(50_000 + it) }
        parts.forEachIndexed { i, b -> files["/hls/hi/seg$i.ts"] = b }
        files["/hls/master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=300000,RESOLUTION=640x360
            lo/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1920x1080
            hi/index.m3u8
        """.trimIndent().toByteArray()
        files["/hls/hi/index.m3u8"] = buildString {
            append("#EXTM3U\n#EXT-X-TARGETDURATION:4\n")
            parts.indices.forEach { append("#EXTINF:4.0,\nseg$it.ts\n") }
            append("#EXT-X-ENDLIST\n")
        }.toByteArray()
        val j = job("/hls/master.m3u8", stream = true)
        engine.run(j)
        assertArrayEquals(parts.reduce { a, b -> a + b }, j.partFile.readBytes())
        assertEquals("ts", j.streamExtension)
        assertTrue(!j.workDir.exists())
    }

    @Test fun neverSavesAPictureWithoutItsSound() = runBlocking {
        files["/x/master.m3u8"] = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="Audio",URI="sound.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1920x1080,AUDIO="a"
            picture.m3u8
        """.trimIndent().toByteArray()
        try { engine.run(job("/x/master.m3u8", stream = true)); fail("the media engine joins these") }
        catch (e: app.cookies.browser.downloads.SeparateSoundException) {}
        // A sound group that's inside the same pieces is an ordinary stream.
        assertTrue(!HlsParser.parseMaster("#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",NAME=\"Main\"\n#EXT-X-STREAM-INF:BANDWIDTH=1,AUDIO=\"a\"\nv.m3u8\n", "https://a.example/m.m3u8").single().separateAudio)
    }

    @Test fun aPlaylistThatNeverEndsIsRefused() = runBlocking {
        files["/endless.m3u8"] = ("#EXTM3U\n" + "#EXTINF:4,\nseg.ts\n".repeat(1_100_000)).toByteArray()
        try { engine.run(job("/endless.m3u8", stream = true)); fail("should refuse") } catch (e: UnsupportedStreamException) {
            assertTrue(e.message!!.contains("too long"))
        }
    }

    @Test fun refusesEncryptedStreams() = runBlocking {
        files["/enc.m3u8"] = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"k.key\"\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST\n".toByteArray()
        try { engine.run(job("/enc.m3u8", stream = true)); fail("should refuse") } catch (e: UnsupportedStreamException) {}
    }

    @Test fun plannerCoversEveryByte() {
        val total = 10_000_003L
        val segs = SegmentPlanner.plan(total, 8)
        assertEquals(8, segs.size)
        assertEquals(0L, segs.first().start)
        assertEquals(total - 1, segs.last().end)
        segs.zipWithNext().forEach { (a, b) -> assertEquals(a.end + 1, b.start) }
        val piece = segs[0].split(SegmentPlanner.MIN_SPLIT)!!
        assertEquals(segs[0].end + 1, piece.start)
        assertEquals(1, SegmentPlanner.plan(1000, 8).size)
    }

    @Test fun hlsAttributesAndResolve() {
        val a = HlsParser.attributes("BANDWIDTH=128000,CODECS=\"avc1.4d401e,mp4a.40.2\",RESOLUTION=640x360")
        assertEquals("avc1.4d401e,mp4a.40.2", a["CODECS"])
        assertEquals("640x360", a["RESOLUTION"])
        assertEquals("https://cdn.x.com/v/a/seg1.ts?t=1", HlsParser.resolve("https://cdn.x.com/v/a/index.m3u8?t=9", "seg1.ts?t=1"))
        assertEquals("https://cdn.x.com/abs.ts", HlsParser.resolve("https://cdn.x.com/v/a/index.m3u8", "/abs.ts"))
    }
}
