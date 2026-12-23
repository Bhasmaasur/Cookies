package app.cookies.browser.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Local browsing history: kept on the device only, used for suggestions and shortcuts. */
class HistoryStore(context: Context, private val scope: CoroutineScope) {
    class Entry(val url: String, var title: String, var visits: Int, var lastVisit: Long)
    data class Site(val host: String, val url: String, val title: String)

    private val file = File(context.filesDir, "history.json")
    private val entries = LinkedHashMap<String, Entry>()
    private var saveJob: Job? = null
    private val fileWrites = Mutex()
    /** False until the saved history has been read: saving before then would write over it. */
    private var ready = false

    /** Bumped on every change so Compose can observe the store. */
    var version by mutableIntStateOf(0)
        private set

    init {
        scope.launch(Dispatchers.IO) {
            val loaded = runCatching {
                if (!file.exists()) return@runCatching emptyList()
                val arr = JSONArray(file.readText())
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Entry(o.getString("u"), o.optString("t"), o.optInt("v", 1), o.optLong("l"))
                }
            }.getOrDefault(emptyList())
            withContext(Dispatchers.Main) {
                // A clear request while the read was running takes precedence over the old snapshot.
                if (ready) return@withContext
                // Pages visited while the file was still loading are kept (and counted on top).
                val early = LinkedHashMap(entries)
                entries.clear()
                loaded.forEach { entries[it.url] = it }
                early.values.forEach { e ->
                    val old = entries.remove(e.url)
                    if (old != null) e.visits += old.visits
                    entries[e.url] = e
                }
                ready = true
                version++
                if (early.isNotEmpty()) scheduleSave()
            }
        }
    }

    fun record(url: String, title: String) {
        if (!url.startsWith("http")) return
        val e = entries.getOrPut(url) { Entry(url, title, 0, 0) }
        e.visits++
        e.lastVisit = System.currentTimeMillis()
        if (title.isNotBlank()) e.title = title
        if (entries.size > MAX) {
            entries.values.sortedBy { it.lastVisit }.take(entries.size - MAX).forEach { entries.remove(it.url) }
        }
        version++
        scheduleSave()
    }

    fun updateTitle(url: String, title: String) {
        val e = entries[url] ?: return
        if (title.isNotBlank() && e.title != title) { e.title = title; version++; scheduleSave() }
    }

    fun topSites(n: Int): List<Site> = entries.values
        .groupBy { UrlUtils.displayHost(it.url) }
        .filterKeys { it.isNotEmpty() }
        .map { (host, list) -> Triple(host, list.sumOf { it.visits }, list.maxBy { it.lastVisit }) }
        .sortedByDescending { it.second }
        .take(n)
        .map { (host, _, latest) -> Site(host, "https://${UrlUtils.host(latest.url)}/", shortName(latest.title, host)) }



    fun suggest(query: String, n: Int): List<Entry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return entries.values.asSequence()
            .filter { it.url.lowercase().contains(q) || it.title.lowercase().contains(q) }
            .sortedWith(compareByDescending<Entry> { UrlUtils.displayHost(it.url).startsWith(q) }.thenByDescending { it.visits })
            .take(n).toList()
    }

    /** Something searched for, whichever engine it was with, and its results pages in the history. */
    class Search(val query: String, val urls: List<String>)

    private var searchesOf = -1
    private var searchesNow: List<Search> = emptyList()

    /**
     * What you searched for, latest first, each once. Read from the results pages in the history, so
     * it goes when they go, and private tabs never add to it.
     */
    fun searches(): List<Search> {
        if (searchesOf != version) {
            val found = LinkedHashMap<String, Pair<String, MutableList<String>>>()
            for (e in all()) {
                val q = SearchEngine.queryOf(e.url) ?: continue
                found.getOrPut(q.lowercase()) { q to mutableListOf() }.second.add(e.url)
            }
            searchesNow = found.values.map { Search(it.first, it.second) }
            searchesOf = version
        }
        return searchesNow
    }

    fun forget(search: Search) {
        if (search.urls.count { entries.remove(it) != null } > 0) { version++; scheduleSave() }
    }

    /** Whether a page of [host] has opened over an encrypted connection before, as far as the history goes. */
    fun openedSecurely(host: String): Boolean = host.isNotEmpty() && entries.keys.any { it.startsWith("https://$host/") || it == "https://$host" }

    /** Every entry, most recent first. */
    fun all(): List<Entry> = entries.values.sortedByDescending { it.lastVisit }

    fun delete(url: String) {
        if (entries.remove(url) != null) { version++; scheduleSave() }
    }

    /** Adds entries from a backup, keeping whichever visit is newer. */
    fun merge(incoming: List<Entry>): Int {
        var added = 0
        for (e in incoming) {
            if (!e.url.startsWith("http")) continue
            val cur = entries[e.url]
            if (cur == null) { entries[e.url] = Entry(e.url, e.title, e.visits, e.lastVisit); added++ }
            else if (e.lastVisit > cur.lastVisit) { cur.lastVisit = e.lastVisit; cur.visits = maxOf(cur.visits, e.visits) }
        }
        version++
        scheduleSave()
        return added
    }

    fun clear() {
        ready = true
        entries.clear()
        searchesNow = emptyList()
        version++
        saveJob?.cancel()
        // Queue the deletion now, behind an in-progress write and ahead of any later save.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            fileWrites.withLock {
                withContext(Dispatchers.IO) {
                    file.delete()
                    File(file.path + ".tmp").delete()
                }
            }
        }
    }

    private fun scheduleSave() {
        if (!ready) return
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.Main.immediate) {
            delay(1500)
            // Take one snapshot after a burst of visits and title changes.
            val snapshot = entries.values.map { Entry(it.url, it.title, it.visits, it.lastVisit) }
            fileWrites.withLock {
                withContext(Dispatchers.IO) {
                    val arr = JSONArray()
                    snapshot.forEach { arr.put(JSONObject().put("u", it.url).put("t", it.title).put("v", it.visits).put("l", it.lastVisit)) }
                    val tmp = File(file.path + ".tmp")
                    try {
                        tmp.writeText(arr.toString())
                        if (!tmp.renameTo(file)) tmp.delete()
                    } catch (_: java.io.IOException) {
                        tmp.delete()
                    }
                }
            }
        }
    }

    companion object {
        const val MAX = 800

        /** "The Verge | Tech news" → "The Verge"; falls back to the domain name. */
        fun shortName(title: String, host: String): String {
            val first = title.split(" | ", " - ", " – ", " — ", ": ", " · ").firstOrNull()?.trim().orEmpty()
            return if (first.length in 2..16) first else host.substringBefore('.')
        }
    }
}
