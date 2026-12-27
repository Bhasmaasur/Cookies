package app.cookies.browser.downloads

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.concurrent.thread

/** The app's real engine and the script that starts it, run by this computer's own Python. */
class EngineRunnerTest {
    @get:Rule val folder = TemporaryFolder()
    private val raw = listOf(File("src/main/res/raw"), File("app/src/main/res/raw")).first { it.isDirectory }
    private val engine = File(raw, "ytdlp")
    private val runner by lazy { EngineRunner("python3", File(raw, "engine_start.py"), mapOf("PYTHONDONTWRITEBYTECODE" to "1", "PYTHONUTF8" to "1")) }
    private val server = MockWebServer()

    @Before fun python() = assumeTrue(runCatching {
        ProcessBuilder("python3", "-c", "import sys; sys.exit(sys.version_info < (3, 11))").start().waitFor() == 0
    }.getOrDefault(false))
    @After fun end() { runner.cool(); server.close() }

    private val quiet = listOf("--ignore-config", "--no-warnings", "--cache-dir", "/dev/null")

    @Test fun theLineIsAsciiWhateverIsInIt() {
        assertEquals("[\"a b\",\"\\u0928\\u0926\\u0940\\nx\"]\n", String(EngineRunner.line(org.json.JSONArray(listOf("a b", "नदी\nx"))), Charsets.UTF_8))
    }

    @Test fun oneThatWaitsRunsTheSameAsOneThatDoesnt() {
        assertEquals(SiteEngine.BUNDLED_VERSION, runner.run(engine, listOf("--version"), "cold").out.trim())
        runner.warm(engine)
        val lines = ArrayList<String>()
        val answer = runner.run(engine, listOf("--version"), "warm") { lines += it }
        assertEquals(0, answer.code)
        assertEquals(listOf(SiteEngine.BUNDLED_VERSION), lines)
        // Let go before it had anything to do: it just ends.
        runner.warm(engine); runner.cool()
    }

    @Test fun theCompiledCopyGivesTheSameAnswers() {
        val copy = folder.newFile("copy")
        assertTrue(runner.compile(engine, copy))
        assertEquals(SiteEngine.BUNDLED_VERSION, runner.run(copy, listOf("--version"), "1").out.trim())
        val list = listOf("--ignore-config", "--list-extractors")
        assertEquals(runner.run(engine, list, "2").out, runner.run(copy, list, "3").out)
    }

    @Test fun aDamagedCopyOrEngineIsNoticedAsOneThatCannotStart() {
        val bad = folder.newFile("bad").apply { writeText("not an engine") }
        val answer = runner.run(bad, listOf("--version"), "1")
        assertTrue(answer.code > 0)
        assertTrue(answer.err, SiteEngine.cannotStart(answer.err))
    }

    /** Pressing the button right after the link was read: the page isn't asked for again. */
    @Test fun whatWasReadIsEnoughToSaveTheVideo() {
        val film = ByteArray(300_000) { (it % 251).toByte() }
        var pages = 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = if (request.path == "/film.html") {
                pages++
                MockResponse().setHeader("Content-Type", "text/html").setBody("<title>River film</title><video src=\"/clip.mp4\"></video>")
            } else MockResponse().setHeader("Content-Type", "video/mp4").setBody(Buffer().write(film))
        }
        server.start()
        val url = server.url("/film.html").toString()
        val json = runner.run(engine, quiet + listOf("--dump-single-json", "--flat-playlist", url), "read").out.lines().last { it.startsWith("{") }
        assertTrue(JSONObject(json).getString("title").startsWith("River film"))
        val read = pages
        assertTrue(read > 0)
        val known = folder.newFile("known.json").apply { writeText(json) }
        val lines = ArrayList<String>()
        val answer = runner.run(engine, quiet + listOf("--load-info-json", known.path, "--newline", "--no-playlist", "--playlist-items", "1",
            "-o", File(folder.root, "%(title)s.%(ext)s").path, "-f", "bv*+ba/b", url), "save") { lines += it }
        assertEquals(answer.err, 0, answer.code)
        assertEquals(read, pages)
        val saved = folder.root.listFiles()!!.single { it.extension == "mp4" }
        assertTrue(saved.readBytes().contentEquals(film))
        assertTrue(lines.any { SiteEngine.titleIn(it)?.startsWith("River film") == true })
        // Addresses that stopped working are an error, after which SiteEngine reads the page again.
        known.writeText(json.replace("/clip.mp4", "/gone/clip.mp4"))
        val before = server.dispatcher
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = if (request.path!!.startsWith("/gone")) MockResponse().setResponseCode(403) else before.dispatch(request)
        }
        val gone = runner.run(engine, quiet + listOf("--load-info-json", known.path, "-o", File(folder.root, "again.%(ext)s").path, url), "again")
        assertTrue(gone.code > 0 && "ERROR:" in gone.err)
    }

    @Test fun stoppedItEndsRightAway() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.start()
        var how: Throwable? = null
        val run = thread { how = runCatching { runner.run(engine, quiet + listOf("--dump-single-json", server.url("/x").toString()), "7") }.exceptionOrNull() }
        server.takeRequest()
        val at = System.nanoTime()
        runner.stop("7"); runner.stop("another")
        run.join(10_000)
        assertFalse(run.isAlive)
        assertTrue("took ${(System.nanoTime() - at) / 1_000_000} ms", System.nanoTime() - at < 3_000_000_000)
        assertTrue(how.toString(), how is EngineStopped)
    }
}
