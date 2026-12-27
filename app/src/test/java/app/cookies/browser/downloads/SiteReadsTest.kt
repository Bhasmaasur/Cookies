package app.cookies.browser.downloads

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Closing "Download from a link" and opening it again must not start over. */
@OptIn(ExperimentalCoroutinesApi::class)
class SiteReadsTest {
    private val asked = ArrayList<String>()
    private val stopped = ArrayList<String>()
    private val answers = HashMap<String, CompletableDeferred<String>>()

    private fun TestScope.reads() = SiteReads(CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext[Job])), now = { testScheduler.currentTime }) { url ->
        asked += url
        try { answers.getOrPut(url) { CompletableDeferred() }.await() } catch (e: CancellationException) { stopped += url; throw e }
    }

    @Test fun reopenedItCarriesOnAndIsRememberedForAWhile() = runTest {
        val reads = reads()
        val first = launch { reads.get("a", "a") }
        runCurrent(); first.cancelAndJoin()
        advanceTimeBy(5_000)
        val again = async { reads.get("a", "a") }
        runCurrent()
        answers["a"]!!.complete("film")
        assertEquals("film", again.await())
        assertEquals("film", reads.get("a", "a"))
        assertEquals("film", reads.known("a"))
        assertEquals("read once", listOf("a"), asked)
        advanceTimeBy(SiteReads.FRESH + 1)
        assertNull(reads.known("a"))
        assertEquals("film", reads.get("a", "a"))
        assertEquals(listOf("a", "a"), asked)
    }

    @Test fun nobodyComesBackSoItStops() = runTest {
        val reads = reads()
        val first = launch { reads.get("a", "a") }
        runCurrent(); first.cancelAndJoin()
        advanceTimeBy(SiteReads.LINGER - 1); runCurrent()
        assertTrue(stopped.isEmpty())
        advanceTimeBy(2); runCurrent()
        assertEquals(listOf("a"), stopped)
        assertNull(reads.known("a"))
    }

    @Test fun anotherLinkStopsTheOneNobodyWaitsFor() = runTest {
        val reads = reads()
        val first = launch { reads.get("a", "a") }
        runCurrent(); first.cancelAndJoin()
        val second = async { reads.get("b", "b") }
        runCurrent()
        assertEquals(listOf("a"), stopped)
        // A download waits for the second one, though its sheet has closed: it goes on.
        val download = async { reads.known("b") }
        runCurrent(); second.cancelAndJoin()
        val third = launch { reads.get("c", "c") }
        runCurrent()
        assertEquals(listOf("a"), stopped)
        answers["b"]!!.complete("song")
        assertEquals("song", download.await())
        third.cancelAndJoin()
    }

    @Test fun aFailureIsNotKept() = runTest {
        val reads = reads()
        answers["a"] = CompletableDeferred<String>().apply { completeExceptionally(SiteException("No connection")) }
        assertEquals("No connection", runCatching { reads.get("a", "a") }.exceptionOrNull()?.message)
        assertNull(reads.known("a"))
        answers["a"] = CompletableDeferred("film")
        assertEquals("film", reads.get("a", "a"))
    }
}
