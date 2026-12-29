package app.cookies.browser.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Bookmark(val id: Long, val url: String, val title: String, val createdAt: Long)

/** Bookmarks, kept on the device. Newest first. Main-thread only. */
class BookmarkStore(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "bookmarks.json")
    val items = mutableStateListOf<Bookmark>()
    private var saveJob: Job? = null
    private var last = 0L

    init {
        runCatching { BookmarkCodec.fromJson(JSONArray(file.readText())) }.getOrNull()?.let { saved ->
            // Two with one number, from an import that gave the same twice: the list can't be shown with both.
            val seen = HashSet<Long>()
            items.addAll(saved.map { if (seen.add(it.id)) it else it.copy(id = newId()) })
        }
    }

    fun isBookmarked(url: String) = items.any { same(it.url, url) }

    fun find(url: String) = items.firstOrNull { same(it.url, url) }

    fun add(url: String, title: String): Bookmark {
        find(url)?.let { return it }
        val b = Bookmark(newId(), url, title.ifBlank { url }, System.currentTimeMillis())
        items.add(0, b)
        save()
        return b
    }

    fun toggle(url: String, title: String): Boolean {
        val existing = find(url)
        return if (existing != null) { remove(existing.id); false } else { add(url, title); true }
    }

    fun update(id: Long, url: String, title: String) {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return
        items[i] = items[i].copy(url = url.trim(), title = title.trim().ifBlank { url.trim() })
        save()
    }

    fun remove(id: Long) { items.removeAll { it.id == id }; save() }

    /** Adds bookmarks that aren't here yet. Returns how many were new. */
    fun merge(incoming: List<Bookmark>): Int {
        // One look at what's here, not one for each of the thousands an export can hold.
        val here = items.mapTo(HashSet()) { it.url.trimEnd('/') }
        val new = incoming.sortedBy { it.createdAt }.filter { it.url.startsWith("http") && here.add(it.url.trimEnd('/')) }
        if (new.isEmpty()) return 0
        items.addAll(0, new.map { it.copy(id = newId()) }.asReversed())
        save()
        return new.size
    }

    /** Never the same twice, however many are made at once. */
    private fun newId() = (System.currentTimeMillis() * 100).coerceAtLeast(last + 1).also { last = it }

    /** The same address, with or without a slash at its end. Asked for every bookmark each time the bar is drawn. */
    private fun same(a: String, b: String): Boolean {
        var n = a.length; while (n > 0 && a[n - 1] == '/') n--
        var m = b.length; while (m > 0 && b[m - 1] == '/') m--
        return n == m && a.regionMatches(0, b, 0, n)
    }

    private fun save() {
        saveJob?.cancel()
        val now = items.toList()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(300)
            // One at a time: a save that has begun is finished before a newer one follows.
            synchronized(file) { file.replaceWith(BookmarkCodec.toJson(now).toString().toByteArray()) }
        }
    }
}

/** JSON and the standard bookmarks.html format that Chrome, Brave and Firefox import and export. */
object BookmarkCodec {
    fun toJson(list: List<Bookmark>): JSONArray = JSONArray().apply {
        list.forEach { put(JSONObject().put("id", it.id).put("url", it.url).put("title", it.title).put("created", it.createdAt)) }
    }

    fun fromJson(arr: JSONArray): List<Bookmark> = (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val url = o.optString("url")
        if (!url.startsWith("http")) return@mapNotNull null
        Bookmark(o.optLong("id", i.toLong()), url, o.optString("title").ifBlank { url }, o.optLong("created"))
    }

    fun toHtml(list: List<Bookmark>): String = buildString {
        append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
        append("<!-- This is an automatically generated file. It will be read and overwritten. DO NOT EDIT! -->\n")
        append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
        append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        append("    <DT><H3>Cookies</H3>\n    <DL><p>\n")
        for (b in list) {
            append("        <DT><A HREF=\"").append(escape(b.url)).append("\" ADD_DATE=\"").append(b.createdAt / 1000)
                .append("\">").append(escape(b.title)).append("</A>\n")
        }
        append("    </DL><p>\n</DL><p>\n")
    }

    private val anchor = Regex("<A\\s+([^>]*)>(.*?)</A>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val hrefAttr = Regex("HREF\\s*=\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE)
    private val dateAttr = Regex("ADD_DATE\\s*=\\s*\"(\\d+)\"", RegexOption.IGNORE_CASE)

    fun fromHtml(html: String): List<Bookmark> = anchor.findAll(html).mapIndexedNotNull { i, m ->
        val attrs = m.groupValues[1]
        val url = unescape(hrefAttr.find(attrs)?.groupValues?.get(1) ?: return@mapIndexedNotNull null)
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@mapIndexedNotNull null
        val title = unescape(m.groupValues[2].replace(Regex("<[^>]+>"), "")).trim()
        val date = dateAttr.find(attrs)?.groupValues?.get(1)?.toLongOrNull()?.times(1000) ?: 0L
        Bookmark(i.toLong(), url, title.ifBlank { url }, date)
    }.toList()

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&#x27;", "'").replace("&amp;", "&")
}
