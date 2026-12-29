package app.cookies.browser.data

import android.app.Application
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** What's kept on the phone: whole or as it was, whatever happens while it's being written. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SavedFilesTest {
    private val context: Application = RuntimeEnvironment.getApplication()

    @Test fun aFileThatCantBeWrittenKeepsWhatItHad() {
        val file = File(context.filesDir, "list.json")
        assertTrue(file.replaceWith("one".toByteArray()))
        assertTrue(file.replaceWith("two".toByteArray(), settled = false))
        assertEquals("two", file.readText())
        // Nothing can be written beside it: as on a phone that is full. This used to close the app during a big download.
        File(file.path + ".tmp").mkdirs()
        File(file.path + ".tmp", "in the way").writeText("x")
        assertFalse(file.replaceWith("three".toByteArray()))
        assertEquals("two", file.readText())
        assertFalse(File(context.filesDir, "no such folder/list.json").replaceWith("x".toByteArray()))
    }

    /** Bringing in another browser's bookmarks compared each with all the others, on the thread that draws the screen. */
    @Test fun thousandsOfBookmarksComeInAtOnceAndEachOnce() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val store = BookmarkStore(context, scope)
            store.add("https://here.example/", "Here")
            val incoming = (0 until 8_000).map { Bookmark(0, "https://site.example/a-page-with-a-longer-address/${it / 2}" + if (it % 2 == 0) "/" else "", "Page ${it / 2}", it.toLong()) } +
                Bookmark(0, "https://here.example", "Here again", 9_000) + Bookmark(0, "javascript:alert(1)", "Not a page", 9_001)
            val began = System.nanoTime()
            assertEquals(4_000, store.merge(incoming))
            val ms = (System.nanoTime() - began) / 1_000_000
            assertTrue("$ms ms", ms < 1_000)
            assertEquals(4_001, store.items.size)
            assertEquals("newest first", "Page 3999", store.items.first().title)
            assertEquals("Here", store.items.last().title)
            assertEquals("each has a number of its own", store.items.size, store.items.mapTo(HashSet()) { it.id }.size)
            assertTrue(store.isBookmarked("https://site.example/a-page-with-a-longer-address/7//"))
            assertTrue(store.isBookmarked("https://here.example"))
            assertFalse(store.isBookmarked("https://site.example/a-page-with-a-longer-address"))
            shadowOf(Looper.getMainLooper()).idle()
        } finally { scope.cancel() }
    }

    /** Two bookmarks with the same number: the Bookmarks page closed the app each time it was opened. */
    @Test fun bookmarksSavedWithTheSameNumberGetTheirOwn() {
        File(context.filesDir, "bookmarks.json").writeText("""[{"id":7,"url":"https://a.example/","title":"A","created":1},{"id":7,"url":"https://b.example/","title":"B","created":2},{"id":8,"url":"https://c.example/","title":"C","created":3}]""")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val items = BookmarkStore(context, scope).items
            assertEquals(listOf("A", "B", "C"), items.map { it.title })
            assertEquals(3, items.mapTo(HashSet()) { it.id }.size)
        } finally { scope.cancel() }
    }
}
