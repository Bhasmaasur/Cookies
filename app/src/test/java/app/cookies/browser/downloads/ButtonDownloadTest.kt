package app.cookies.browser.downloads

import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.Grabber
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Download buttons that don't name the file ("EPUB, 545 KB" on "/dl/abc"), as digital libraries,
 * journals and file hosts make them: the link needs the signed-in session's cookie, counts each
 * visit, redirects to a file server whose address works once, and names the file in its headers.
 * Two local servers stand in for the site (127.0.0.1) and its file server ("localhost").
 */
class ButtonDownloadTest {
    private lateinit var site: MockWebServer
    private lateinit var files: MockWebServer
    private lateinit var dir: File
    private val book = Random(3).nextBytes(558_080)

    /** The browser's cookie store: host → "name=value; …". */
    private val browserCookies = Collections.synchronizedMap(HashMap<String, MutableMap<String, String>>())
    private val store = object : CookieStore {
        override fun get(url: String): String? =
            browserCookies[url.toHttpUrl().host]?.entries?.joinToString("; ") { "${it.key}=${it.value}" }?.ifEmpty { null }
        override fun set(url: String, setCookie: String) {
            val pair = setCookie.substringBefore(';')
            browserCookies.getOrPut(url.toHttpUrl().host) { HashMap() }[pair.substringBefore('=')] = pair.substringAfter('=')
        }
    }
    private val client = OkHttpClient.Builder().readTimeout(10, TimeUnit.SECONDS).cookieJar(WebViewCookieJar(store)).build()
    private val engine = DownloadEngine(client)

    private val linkVisits = AtomicInteger(0)
    private val tokensUsed = Collections.synchronizedSet(HashSet<String>())
    private val fileServerCookies = Collections.synchronizedList(ArrayList<String>())
    private var tokenSeq = 0
    private var fileType = "application/epub+zip"
    private var fileBody: ByteArray? = null
    private var sendDisposition = true

    private val siteHost get() = "127.0.0.1"
    private fun siteUrl(path: String) = site.url(path).newBuilder().host(siteHost).build().toString()
    private fun filesUrl(path: String) = files.url(path).newBuilder().host("localhost").build().toString()

    @Before fun setUp() {
        dir = Files.createTempDirectory("cookies-dl").toFile()
        files = MockWebServer()
        files.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                request.getHeader("Cookie")?.let { fileServerCookies.add(it) }
                val token = request.requestUrl!!.pathSegments.last()
                // Each file address works for one request only.
                if (!tokensUsed.add(token)) return MockResponse().setResponseCode(410).setBody("Link expired")
                val body = fileBody ?: book
                val range = request.getHeader("Range")
                val r = if (range != null) {
                    val (s, e) = range.removePrefix("bytes=").split('-').map { it.toLongOrNull() }
                    val start = s ?: 0L
                    val end = minOf(e ?: (body.size - 1L), body.size - 1L)
                    MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes $start-$end/${body.size}")
                        .setBody(Buffer().write(body.copyOfRange(start.toInt(), end.toInt() + 1)))
                } else MockResponse().setBody(Buffer().write(body))
                r.setHeader("Content-Type", fileType).setHeader("Accept-Ranges", "bytes")
                if (sendDisposition) r.setHeader("Content-Disposition", "attachment; filename=\"book.epub\"; filename*=UTF-8''Yesteryear%20%28Caro%20Claire%20Burke%29.epub")
                return r
            }
        }
        files.start()
        site = MockWebServer()
        site.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: "/"
                val cookie = request.getHeader("Cookie").orEmpty()
                return when {
                    path == "/login" -> MockResponse().setHeader("Content-Type", "text/html; charset=utf-8")
                        .setBody("<!DOCTYPE html><html><head><title>Sign in</title></head><body><form>…</form></body></html>")
                    path.startsWith("/dl/") && !path.endsWith("/go") -> {
                        linkVisits.incrementAndGet()
                        if ("session=signed-in" !in cookie) MockResponse().setResponseCode(302).setHeader("Location", "/login")
                        // A ticket cookie set on the way, needed on the next hop (common with download pages).
                        else MockResponse().setResponseCode(302).setHeader("Set-Cookie", "ticket=t${linkVisits.get()}; Path=/")
                            .setHeader("Location", "$path/go")
                    }
                    path.endsWith("/go") -> {
                        if ("ticket=" !in cookie) MockResponse().setResponseCode(403)
                        else MockResponse().setResponseCode(302).setHeader("Location", filesUrl("/f/token${++tokenSeq}"))
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        site.start()
    }

    @After fun tearDown() {
        site.shutdown(); files.shutdown(); dir.deleteRecursively()
    }

    private fun job(url: String, single: Boolean = false, fallback: String? = null) =
        DownloadJob(1, url, mapOf("User-Agent" to "test", "Referer" to siteUrl("/book/abc")), File(dir, "1.part"), File(dir, "1.d"), 4, false).apply {
            singleRequest = single
            fallbackUrl = fallback
        }

    private fun signIn() = store.set(siteUrl("/"), "session=signed-in; Path=/")

    @Test fun grabbedButtonDownloadsWithOneVisitAndTheServersName() = runBlocking {
        signIn()
        val j = job(siteUrl("/dl/abc"), single = true)
        engine.run(j)
        assertArrayEquals(book, j.partFile.readBytes())
        assertEquals("Yesteryear (Caro Claire Burke).epub", j.suggestedName)
        assertEquals("application/epub+zip", j.mime)
        assertEquals(1, linkVisits.get()) // the site counts this as one download, not two
        // The ticket cookie set on the redirect was kept by the browser and sent on the next hop.
        assertTrue(browserCookies[siteHost]!!.containsKey("ticket"))
        // The site's cookies never went to the file server.
        assertTrue(fileServerCookies.none { "session=" in it })
    }

    @Test fun tappedButtonWhoseAddressWebViewAlreadyUsedStartsAgainFromTheLink() = runBlocking {
        signIn()
        // WebView followed the link and used the file address before handing it over.
        tokensUsed.add("token99")
        val j = job(filesUrl("/f/token99"), fallback = siteUrl("/dl/abc"))
        engine.run(j)
        assertArrayEquals(book, j.partFile.readBytes())
        assertEquals("Yesteryear (Caro Claire Burke).epub", j.suggestedName)
        assertEquals(1, linkVisits.get())
    }

    @Test fun pastedLinkWhoseFileAddressOnlyWorksOnceStillDownloads() = runBlocking {
        // The ordinary path (size check, then the download) on a file address that works once: the
        // size check uses it up, so the download starts again from the link, once.
        signIn()
        val j = job(siteUrl("/dl/abc"))
        engine.run(j)
        assertArrayEquals(book, j.partFile.readBytes())
        assertEquals(2, linkVisits.get())
    }

    @Test fun signInPageIsNeverSavedAsTheBook() = runBlocking {
        for (single in listOf(true, false)) {
            val j = job(siteUrl("/dl/abc"), single = single)
            try {
                engine.run(j)
                fail("a sign-in page was saved as the file (single=$single)")
            } catch (e: NotAFileException) {
                // expected
            }
        }
    }

    @Test fun mislabelledFilesAndRealPageDownloadsStillSave() = runBlocking {
        signIn()
        // Sent as text/html, with no file name, but it's plain text: looked at, then saved.
        fileType = "text/html"
        sendDisposition = false
        fileBody = "Chapter 1\nIt was a bright cold day.\n".toByteArray()
        var j = job(siteUrl("/dl/abc"), single = true)
        engine.run(j)
        assertArrayEquals(fileBody, j.partFile.readBytes())
        // An HTML file asked for on purpose (an .html download) is saved as it is.
        fileBody = "<!doctype html><html><body>Saved page</body></html>".toByteArray()
        j = job(siteUrl("/dl/abc"), single = true).apply { expectsPage = true }
        File(dir, "1.part").delete()
        engine.run(j)
        assertArrayEquals(fileBody, j.partFile.readBytes())
    }

    @Test fun cookieJarGivesEachHostItsOwnCookies() {
        store.set("https://a.example.com/", "x=1")
        store.set("https://b.example.org/", "y=2")
        val jar = WebViewCookieJar(store)
        assertEquals(listOf("x=1"), jar.loadForRequest("https://a.example.com/p".toHttpUrl()).map { "${it.name}=${it.value}" })
        assertEquals(listOf("y=2"), jar.loadForRequest("https://b.example.org/".toHttpUrl()).map { "${it.name}=${it.value}" })
        assertTrue(jar.loadForRequest("https://c.example.net/".toHttpUrl()).isEmpty())
        // Odd values the browser accepts don't break the request.
        val names = WebViewCookieJar.parse("a=1; b=\"q r\"; =bad; c", "https://x.com/".toHttpUrl()).map { it.name }
        assertTrue(names.containsAll(listOf("a", "c")) && "" !in names)
    }

    // ------------------------------------------------------------------ recognizing the buttons

    @Test fun writesTheGrabberScanForPageTests() {
        // tools/page-script-tests/grabber-test.js runs it in a simulated page.
        File("build").mkdirs()
        File("build/cookies-grab-scan.js").writeText(app.cookies.browser.grabber.GrabScript.SCAN)
        assertTrue(app.cookies.browser.grabber.GrabScript.SCAN.contains("namedFormat"))
    }

    @Test fun recognizesDownloadButtonsByWhatTheySay() {
        val yes = listOf(
            Triple("EPUB, 545 KB", "/dl/d5g6bQlQqB/abc", "epub"),
            Triple(" pdf , 2.1 MB ", "/book/123", "pdf"),
            Triple("Download PDF", "/paper/55", "pdf"),
            Triple("MOBI", "/get?id=5", "mobi"),
            Triple("fb2 (1,2 МБ)", "/x/9", "fb2"),
            Triple("AZW3", "/download/9", "azw3"),
            Triple("Скачать djvu", "/b/1", "djvu"),
        )
        for ((text, path, fmt) in yes) assertEquals("$text $path", fmt, DownloadLinks.formatNamed(text, path))
        val no = listOf(
            "PDF guide" to "/guides/pdf",
            "What is EPUB?" to "/blog/epub-explained",
            "Convert to PDF and other formats for your reading device, quickly and easily online" to "/dl/1",
            "Download" to "/dl/1",
            "Zipcodes of 2024, 3 MB of data" to "/data/zip",
        )
        for ((text, path) in no) assertNull("$text $path", DownloadLinks.formatNamed(text, path))
        assertEquals(558_080L, DownloadLinks.sizeIn("EPUB, 545 KB"))
        assertEquals(1_258_291L, DownloadLinks.sizeIn("1,2 MB"))
        assertEquals(-1L, DownloadLinks.sizeIn("EPUB"))
        assertEquals("Yesteryear", DownloadLinks.titleForFile("Yesteryear | Caro Claire Burke | Some Library"))
        assertEquals("Yesteryear.epub", DownloadLinks.fileNameFor("Yesteryear | Caro Claire Burke", "EPUB, 545 KB", "epub"))
        assertEquals("EPUB, 545 KB.epub", DownloadLinks.fileNameFor("", "EPUB, 545 KB", "epub"))
    }

    @Test fun grabberListsAndNamesButtonFiles() {
        val json = """[
            {"u":"https://books.example/dl/abc","k":"file","w":0,"h":0,"l":"EPUB, 545 KB","f":"epub"},
            {"u":"https://books.example/files/manual.pdf","k":"link","w":0,"h":0,"l":"Manual"},
            {"u":"https://books.example/dl/abc?convertedTo=pdf","k":"file","w":0,"h":0,"l":"PDF","f":"pdf"}
        ]"""
        val items = Grabber.parseScan(json)
        assertEquals(3, items.size)
        val epub = items[0]
        assertEquals(GrabKind.FILE, epub.kind)
        assertTrue(epub.byLabel)
        assertEquals(558_080L, epub.sizeHint)
        assertEquals("Yesteryear.epub", Grabber.fileName(epub, "Yesteryear | Caro Claire Burke | Library", 0))
        assertEquals("Yesteryear 2.pdf", Grabber.fileName(items[2], "Yesteryear | Caro Claire Burke | Library", 2))
        assertFalse(items[1].byLabel) // named by its address: sized and named as before
        assertEquals("manual.pdf", Grabber.fileName(items[1], "Library", 0))
    }

    @Test fun linkCheckFindsButtonsInPagesAndSpotsSignInPages() {
        val html = """<html><head><title>Yesteryear | Caro Claire Burke | Library</title></head><body>
            <a class="btn addDownloadedBook" href="/dl/d5g6bQlQqB/x1"><i class="icon-download"></i>
              <span class="book-property__extension">epub</span>, 545 KB</a>
            <a href="/blog/what-is-epub">What is EPUB?</a>
            <a href="/files/cover.jpg">Cover</a>
            </body></html>"""
        val found = LinkInspector.scanHtml(html, "https://books.example/book/abc".toHttpUrl())
        val button = found.single { it.url.contains("/dl/") }
        assertEquals("Yesteryear.epub", button.name)
        assertEquals(FileKind.DOCUMENT, button.kind)
        assertTrue(button.byLabel)
        assertEquals(558_080L, button.bytes)
        assertTrue(found.none { it.url.contains("blog") })
        assertTrue(LinkKind.Page("https://books.example/login?next=/dl/1", "Sign in", emptyList()).isSignIn)
        assertTrue(LinkKind.Page("https://books.example/x", "Log in to continue", emptyList()).isSignIn)
        assertFalse(LinkKind.Page("https://books.example/book/abc", "Yesteryear", emptyList()).isSignIn)
    }
}
