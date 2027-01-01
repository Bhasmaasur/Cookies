package app.cookies.browser.downloads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The links being read, and the ones read a moment ago. Reading goes on for a while when nobody waits any more, so that
 * closing the sheet and opening it again doesn't start over; asking for another link stops it. Kept in memory only.
 *
 * @param scope outlives the sheet; it must not end when one of its jobs fails
 */
internal class SiteReads<T : Any>(
    private val scope: CoroutineScope, private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    private val read: suspend (String) -> T,
) {
    private class Entry<T>(val job: Deferred<T>) { var waiting = 0; var leaving: Job? = null; var doneAt = -1L }

    private val entries = LinkedHashMap<String, Entry<T>>()

    /** Reads [url], or joins whoever is reading it. [key] tells apart what the same address would answer differently. */
    suspend fun get(key: String, url: String, read: suspend (String) -> T = this.read): T = wait(key, synchronized(entries) {
        tidy()
        val entry = entries[key] ?: run {
            entries.entries.filter { it.value.waiting == 0 && it.value.job.isActive }.forEach { drop(it.key) }
            Entry(scope.async { read(url) }).also { entries[key] = it }
        }
        join(entry)
    })

    /** What's known of it, or about to be; null when nobody asked for it lately. */
    suspend fun known(key: String): T? = synchronized(entries) { tidy(); entries[key]?.let(::join) }?.let { wait(key, it) }

    private fun join(entry: Entry<T>): Entry<T> { entry.waiting++; entry.leaving?.cancel(); entry.leaving = null; return entry }

    private suspend fun wait(key: String, entry: Entry<T>): T = try {
        entry.job.await().also { synchronized(entries) { if (entry.doneAt < 0) entry.doneAt = now() } }
    } finally {
        synchronized(entries) {
            entry.waiting--
            if (entries[key] === entry && entry.waiting == 0) {
                if (entry.job.isActive) entry.leaving = scope.launch {
                    delay(LINGER)
                    synchronized(entries) { if (entry.waiting == 0 && entry.job.isActive && entries[key] === entry) drop(key) }
                }
                // What went wrong isn't kept: the next try may do better.
                else if (entry.job.getCompletionExceptionOrNull() != null) entries.remove(key)
            }
        }
    }

    private fun drop(key: String) { entries.remove(key)?.job?.cancel() }

    private fun tidy() {
        val time = now()
        entries.values.removeAll { e ->
            if (e.job.isCompleted && e.waiting == 0) {
                if (e.job.getCompletionExceptionOrNull() != null) return@removeAll true
                if (e.doneAt < 0) e.doneAt = time
            }
            e.doneAt >= 0 && e.waiting == 0 && time - e.doneAt > FRESH
        }
        while (entries.count { it.value.job.isCompleted } > MOST) entries.remove(entries.entries.first { it.value.job.isCompleted }.key)
    }

    companion object {
        /** How long reading goes on for nobody. */
        const val LINGER = 60_000L
        /** The addresses of the videos inside work for hours; the title and sizes stay right for longer. */
        const val FRESH = 20 * 60_000L
        private const val MOST = 4
    }
}
