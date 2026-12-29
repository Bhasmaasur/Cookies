package app.cookies.browser.downloads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Sites that guard their files against scripts: they answer with a code of their own (517 here)
 * unless the request looks like the browser's, and sometimes refuse anything but the page itself.
 */
class BrowserDownloadTest {
    private lateinit var server: MockWebServer
    private lateinit var dir: File
    private val book = Random(5).nextBytes(700_000)
    private val seen = Collections.synchronizedList(ArrayList<RecordedRequest>())

    private fun looksLikeBrowser(r: RecordedRequest) =
        r.getHeader("Accept")?.startsWith("text/html") == true && r.getHeader("Accept-Language") != null &&
            r.getHeader("sec-ch-ua")?.contains("Chromium") == true && r.getHeader("Sec-Fetch-Mode") == "navigate" &&
            r.getHeader("Sec-Fetch-Dest") == "document" && r.getHeader("Accept-Encoding") != "identity"

    @Before fun setUp() {
        dir = Files.createTempDirectory("cookies-guard").toFile()
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                seen.add(request)
                return when (request.path) {
                    "/dl/abc" -> if (!looksLikeBrowser(request)) MockResponse().setResponseCode(517)
                        else MockResponse().setResponseCode(302).setHeader("Location", "/file/abc")
                    "/file/abc" -> if (!looksLikeBrowser(request)) MockResponse().setResponseCode(517)
                        else MockResponse().setHeader("Content-Type", "application/epub+zip")
                            .setHeader("Content-Disposition", "attachment; filename=\"Yesteryear.epub\"").setBody(Buffer().write(book))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }

    @After fun tearDown() { server.shutdown(); dir.deleteRecursively() }

    private val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val client = OkHttpClient.Builder().readTimeout(10, TimeUnit.SECONDS).addNetworkInterceptor(BrowserHeaders.SiteInterceptor).build()

    private fun job(headers: Map<String, String>) = DownloadJob(1, server.url("/dl/abc").toString(), headers,
        File(dir, "1.part"), File(dir, "1.d"), 4, false).apply { singleRequest = true }

    @Test fun guardedSiteRefusesTheOldRequestAndAcceptsTheBrowsersOne() = runBlocking {
        val engine = DownloadEngine(client)
        // What 1.13.2 sent: user agent and referer only.
        try {
            engine.run(job(mapOf("User-Agent" to ua, "Referer" to server.url("/book/abc").toString())))
            fail("the guard let a script through")
        } catch (e: HttpStatusException) {
            assertEquals(517, e.code)
            assertTrue(DownloadRepository.pageCanHelp(e))
        }
        // Now: the headers Chrome sends with a tapped link.
        val headers = mapOf("User-Agent" to ua, "Referer" to server.url("/book/abc").toString()) +
            BrowserHeaders.forDownload(ua, listOf(Locale("en", "IN"), Locale("hi", "IN")), listOf("Chromium" to "131", "Not_A Brand" to "24"), stream = false)
        val j = job(headers)
        engine.run(j)
        assertArrayEquals(book, j.partFile.readBytes())
        assertEquals("Yesteryear.epub", j.suggestedName)
        val toFile = seen.last { it.path == "/file/abc" }
        assertEquals("same-origin", toFile.getHeader("Sec-Fetch-Site"))
        assertEquals("?1", toFile.getHeader("sec-ch-ua-mobile"))
        assertEquals("\"Android\"", toFile.getHeader("sec-ch-ua-platform"))
    }

    @Test fun headersReadLikeChromes() {
        assertEquals("en-IN,en;q=0.9,hi-IN;q=0.8,hi;q=0.7", BrowserHeaders.acceptLanguage(listOf(Locale("en", "IN"), Locale("hi", "IN"))))
        assertEquals("en-US,en;q=0.9", BrowserHeaders.acceptLanguage(listOf(Locale.US)))
        assertEquals("\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\"",
            BrowserHeaders.clientHints(listOf("Chromium" to "131", "Not_A Brand" to "24"), true, "Android")["sec-ch-ua"])
        assertEquals(listOf("Chromium" to "131", "Not_A Brand" to "24"), BrowserHeaders.brandsFromUserAgent(ua))
        val desktop = BrowserHeaders.forDownload("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0.0.0 Safari/537.36", listOf(Locale.US), emptyList(), false)
        assertEquals("?0", desktop["sec-ch-ua-mobile"])
        assertEquals("\"Windows\"", desktop["sec-ch-ua-platform"])
        val stream = BrowserHeaders.forDownload(ua, listOf(Locale.US), emptyList(), true)
        assertEquals("cors", stream["Sec-Fetch-Mode"])
        assertFalse(stream.containsKey("Sec-Fetch-User"))
        // Sec-Fetch-Site per hop, as Chrome reports it.
        // A JPG is saved as the JPG it is, not as the WEBP or AVIF a shop would rather send.
        for (u in listOf("https://shop.example/a/saree.jpg?v=1&width=1080", "https://shop.example/A.JPEG", "https://shop.example/logo.png#x"))
            BrowserHeaders.accept(u).let { assertFalse(u, "webp" in it || "avif" in it); assertTrue("*/*" in it && it.startsWith("text/html")) }
        for (u in listOf("https://shop.example/a.webp", "https://shop.example/img?name=a.jpg", "https://shop.example/file.zip"))
            assertEquals(BrowserHeaders.NAVIGATE_ACCEPT, BrowserHeaders.accept(u))
        assertEquals("same-origin", BrowserHeaders.site("https://books.example/b/1", "https://books.example/dl/1".toHttpUrl()))
        assertEquals("same-site", BrowserHeaders.site("https://books.example/b/1", "https://dl.books.example/f/1".toHttpUrl()))
        assertEquals("cross-site", BrowserHeaders.site("https://books.example/b/1", "https://cdn.files.net/f/1".toHttpUrl()))
        assertEquals("none", BrowserHeaders.site(null, "https://cdn.files.net/f/1".toHttpUrl()))
    }

    @Test fun onlyRefusalsGoThroughThePage() {
        for (code in listOf(403, 406, 412, 418, 517, 520, 521, 525, 999)) assertTrue("$code", DownloadRepository.pageCanHelp(HttpStatusException(code)))
        for (code in listOf(400, 401, 404, 410, 416, 429, 500, 502, 503)) assertFalse("$code", DownloadRepository.pageCanHelp(HttpStatusException(code)))
        assertTrue(DownloadRepository.pageCanHelp(javax.net.ssl.SSLHandshakeException("reset")))
        assertFalse(DownloadRepository.pageCanHelp(NotAFileException()))
        assertFalse(DownloadRepository.pageCanHelp(java.net.UnknownHostException()))
    }

    // ------------------------------------------------------------------ through the page

    /** Plays the page: answers "dlget" with the file in pieces, waiting for each piece's ack. */
    private class FakePage(val pages: PageDownloads, val owner: Long, val body: ByteArray, val piece: Int = 262_144) : PageDownloads.Page {
        val asked = ArrayList<JSONObject>()
        var acks = 0
        var fail: JSONObject? = null
        var silent = false
        private var id = ""
        private var at = 0
        private var ended = false
        override fun post(message: String): Boolean {
            when {
                message.startsWith("dlget:") -> {
                    val q = JSONObject(message.removePrefix("dlget:")); asked.add(q); id = q.getString("id")
                    if (silent) return true
                    fail?.let { pages.onMessage(owner, it.put("id", id)); return true }
                    pages.onMessage(owner, JSONObject().put("t", "dlh").put("id", id).put("ty", "application/epub+zip").put("l", body.size)
                        .put("cd", "attachment; filename*=UTF-8''Yesteryear%20%28Burke%29.epub").put("u", "https://cdn.example/f/1"))
                    next()
                }
                message == "dlack:$id" -> { acks++; next() }
            }
            return true
        }
        private fun next() {
            if (ended) return
            if (at >= body.size) { ended = true; pages.onMessage(owner, JSONObject().put("t", "dle").put("id", id)); return }
            val end = minOf(body.size, at + piece)
            val d = Base64.getEncoder().encodeToString(body.copyOfRange(at, end))
            at = end
            pages.onMessage(owner, JSONObject().put("t", "dlc").put("id", id).put("d", d))
        }
    }

    private fun pages(quiet: Long = 60_000, first: Long = 20_000) =
        PageDownloads(CoroutineScope(SupervisorJob() + Dispatchers.IO), { f -> f() }, Dispatchers.IO, quiet, first)

    @Test fun thePageHandsTheFileOverPieceByPiece() = runBlocking {
        val pd = pages()
        val page = FakePage(pd, 7, book)
        val out = File(dir, "page.part")
        var lastProgress = 0L
        val r = pd.fetch(page, 7, "https://books.example/dl/abc", null, out) { done, _ -> lastProgress = done }
        assertArrayEquals(book, out.readBytes())
        assertEquals("Yesteryear (Burke).epub", r.fileName)
        assertEquals("application/epub+zip", r.mime)
        assertEquals(book.size.toLong(), r.bytes)
        assertEquals(book.size.toLong(), lastProgress)
        assertEquals(3, page.acks) // 700 000 bytes in pieces of 256 KB, each acknowledged
        assertEquals("https://books.example/dl/abc", page.asked.single().getString("u"))
    }

    /** What pages send since 2.4.6: bare pieces, a few at once, without waiting for each answer. */
    @Test fun barePiecesSeveralAtOnceArriveInOrder() = runBlocking {
        val pd = pages()
        val said = Collections.synchronizedList(ArrayList<String>())
        val held = ArrayList<Boolean>()
        pd.onChange = { synchronized(held) { held += pd.holds(4) } }
        val page = PageDownloads.Page { m ->
            said += m.substringBefore(':')
            if (m.startsWith("dlget:")) {
                val id = JSONObject(m.removePrefix("dlget:")).getString("id")
                pd.onMessage(4, JSONObject().put("t", "dlh").put("id", id).put("l", book.size))
                for (at in book.indices step 90_000) pd.onPiece(4, "dlc:$id:" + Base64.getEncoder().encodeToString(book.copyOfRange(at, minOf(book.size, at + 90_000))))
                // Not from this tab, not for a download there is, or not a piece at all.
                pd.onPiece(5, "dlc:$id:AAAA"); pd.onPiece(4, "dlc:other:AAAA"); pd.onPiece(4, "dlc:")
                pd.onMessage(4, JSONObject().put("t", "dle").put("id", id))
            }
            true
        }
        val out = File(dir, "bare.part")
        val r = pd.fetch(page, 4, "https://books.example/dl/abc", null, out) { _, _ -> }
        assertArrayEquals(book, out.readBytes())
        assertEquals(book.size.toLong(), r.bytes)
        assertEquals("one answer for each", 8, said.count { it == "dlack" })
        assertFalse("nothing to stop", "dlstop" in said)
        assertEquals("its tab is held on to while it goes on", listOf(true, false), synchronized(held) { held.toList() })
    }

    @Test fun aDamagedPieceOrAPauseStopsThePageToo() = runBlocking {
        val pd = pages()
        val said = Collections.synchronizedList(ArrayList<String>())
        fun page(piece: String) = PageDownloads.Page { m ->
            said += m.substringBefore(':')
            if (m.startsWith("dlget:")) pd.onPiece(4, "dlc:" + JSONObject(m.removePrefix("dlget:")).getString("id") + ":" + piece)
            true
        }
        try { pd.fetch(page("no base64!"), 4, "https://books.example/a", null, File(dir, "x")) { _, _ -> }; fail() }
        catch (e: PageFetchException) { assertTrue(e.message!!, "damaged" in e.message!!) }
        assertEquals("dlstop", said.last())
        said.clear()
        // Paused half way: the page lets go of the connection.
        val going = launch(Dispatchers.IO) { pd.fetch(page("AAAA"), 4, "https://books.example/a", null, File(dir, "x")) { _, _ -> } }
        while ("dlack" !in said) delay(5)
        going.cancelAndJoin()
        assertEquals("dlstop", said.last())
        assertFalse(pd.holds(4))
    }

    @Test fun thePagesOwnRefusalAndAGonePageAreReported() = runBlocking {
        val pd = pages(first = 300)
        val refused = FakePage(pd, 1, book).apply { fail = JSONObject().put("t", "dlx").put("s", 517) }
        try { pd.fetch(refused, 1, "https://x.example/dl", null, File(dir, "a")) {_, _ -> }; fail() } catch (e: HttpStatusException) { assertEquals(517, e.code) }
        val gone = PageDownloads.Page { false }
        try { pd.fetch(gone, 1, "https://x.example/dl", null, File(dir, "b")) {_, _ -> }; fail() } catch (e: PageFetchException) { assertTrue(e.message!!.contains("gone")) }
        val silent = FakePage(pd, 1, book).apply { this.silent = true }
        try { pd.fetch(silent, 1, "https://x.example/dl", null, File(dir, "c")) {_, _ -> }; fail() } catch (e: PageFetchException) { assertTrue(e.message!!.contains("didn't answer")) }
    }

    @Test fun onlyTheAskedPageCanSendTheFile() = runBlocking {
        val pd = pages()
        // Another tab's page tries to slip pieces into this download: ignored.
        val page = object : PageDownloads.Page {
            val real = FakePage(pd, 3, book)
            override fun post(message: String): Boolean {
                if (message.startsWith("dlget:")) {
                    val id = JSONObject(message.removePrefix("dlget:")).getString("id")
                    pd.onMessage(9, JSONObject().put("t", "dlc").put("id", id).put("d", Base64.getEncoder().encodeToString("evil".toByteArray())))
                    pd.onMessage(9, JSONObject().put("t", "dle").put("id", id))
                }
                return real.post(message)
            }
        }
        val out = File(dir, "owned.part")
        pd.fetch(page, 3, "https://books.example/dl/abc", null, out) { _, _ -> }
        assertArrayEquals(book, out.readBytes())
    }
}
