package app.cookies.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Whatever happens to its file, there's always an engine that runs, and never an older one than the app brings. */
class EngineStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val home get() = folder.root
    private val file get() = File(home, "yt-dlp/yt-dlp")
    private fun app(version: String) = EngineStore(home, version) { "engine $version".byteInputStream() }

    private fun EngineStore.download(version: String, early: Boolean = false) {
        emptyCandidate().writeText("engine $version")
        useCandidate(version, early)
    }

    @Test fun anAppUpdateBringsItsNewerEngine() {
        // What youtubedl-android left behind in 2.2.0: a file, and no word of which version it is.
        file.parentFile!!.mkdirs(); file.writeText("engine 2026.12.12")
        val store = app("2027.01.10")
        assertEquals(Engine("2027.01.10", false), store.engine)
        store.prepare()
        assertEquals("engine 2027.01.10", file.readText())
    }

    @Test fun theSameEngineIsLeftAlone() {
        app("2026.12.12").prepare()
        file.setLastModified(1_000_000L)
        app("2026.12.12").prepare()
        assertEquals(1_000_000L, file.lastModified())
    }

    @Test fun aDownloadedEngineStaysUntilTheAppHasANewerOne() {
        app("2026.12.12").apply { prepare(); download("2026.12.22.232701", early = true) }
        val later = app("2026.12.12")
        later.prepare()
        assertEquals(Engine("2026.12.22.232701", true, true), later.engine)
        assertEquals("2026.12.22 (early)", later.engine.label)
        assertEquals("engine 2026.12.22.232701", file.readText())
        val updated = app("2027.01.10")
        updated.prepare()
        assertEquals(Engine("2027.01.10", false), updated.engine)
        assertEquals("engine 2027.01.10", file.readText())
        // The older download isn't remembered either.
        assertFalse(app("2026.12.12").engine.downloaded)
    }

    @Test fun aDamagedOrMissingFileIsReplacedByTheAppsOwn() {
        for (harm in listOf<(File) -> Unit>({ it.writeText("engine 2026.12.2") }, { it.delete() }, { it.writeText("") })) {
            app("2026.12.12").apply { prepare(); download("2027.01.02") }
            harm(file)
            val store = app("2026.12.12")
            store.prepare()
            assertEquals(Engine("2026.12.12", false), store.engine)
            assertEquals("engine 2026.12.12", file.readText())
        }
    }

    @Test fun stoppedHalfwayTheAppsOwnIsUsed() {
        app("2026.12.12").apply { prepare(); download("2027.01.02") }
        // The note of the new one was written, its file not yet moved; and a download that never finished.
        file.writeText("engine 2026.12.12")
        File(home, "yt-dlp/yt-dlp.new").writeText("half")
        val store = app("2026.12.12")
        store.prepare()
        assertEquals("engine 2026.12.12", file.readText())
        assertFalse(store.engine.downloaded)
        assertFalse(store.candidate.exists())
        File(home, "cookies-engine.json").writeText("{")
        assertFalse(app("2026.12.12").engine.downloaded)
    }

    @Test fun theWayBackAndNothingOlder() {
        val store = app("2026.12.12").apply { prepare(); download("2027.01.02") }
        store.emptyCandidate().writeText("engine 2026.12.30")
        assertTrue(runCatching { store.useCandidate("2026.12.30", false) }.isFailure)
        assertEquals("engine 2027.01.02", file.readText())
        store.useBuiltIn()
        assertEquals(Engine("2026.12.12", false), store.engine)
        assertEquals("engine 2026.12.12", file.readText())
        assertFalse(app("2026.12.12").engine.downloaded)
    }

    @Test fun aCompiledCopyIsUsedOnlyWithItsOwnEngineAndPython() {
        fun app(python: String = "3.12") = EngineStore(home, "2026.12.12", { python }) { "engine 2026.12.12".byteInputStream() }.apply { prepare() }
        fun EngineStore.compile() = roomForCompiled().let { it.writeText("compiled"); useCompiled(it); it }
        val store = app()
        assertEquals(file, store.quickest)
        val copy = store.compile()
        assertEquals(copy, store.quickest)
        assertEquals("kept for the next start", copy, app().quickest)
        // Damaged, or the app has another Python by now.
        assertEquals(file, app("3.13").quickest)
        assertFalse(copy.exists())
        app().compile().writeText("damaged")
        assertEquals(file, app().quickest)
        // It doesn't start: not tried again.
        val third = app()
        third.compile()
        assertTrue(third.dropCompiled())
        assertFalse(third.dropCompiled())
        assertEquals(file, third.quickest)
        assertEquals(file, app().quickest)
        // Another engine meanwhile: neither the copy in use nor one still being made belongs to it.
        val fourth = app()
        fourth.compile()
        val late = fourth.roomForCompiled().apply { writeText("compiled") }
        fourth.download("2027.01.02")
        assertEquals(file, fourth.quickest)
        fourth.useCompiled(late)
        assertEquals(file, fourth.quickest)
        assertFalse(late.exists())
    }
}
