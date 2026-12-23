package app.cookies.browser.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Cookies' backup file: one JSON document with settings, look & feel, per-site Shields,
 * bookmarks, the accounts' addresses and (optionally) history. Never contains cookies, passwords,
 * sign-ins or downloads.
 */
object Backup {
    const val FORMAT = "cookies-backup"
    const val VERSION = 1
    const val MAX_BYTES = 20 * 1024 * 1024

    class Parsed(
        val settings: JSONObject?,
        val shieldsOff: JSONArray?,
        val bookmarks: List<Bookmark>,
        val history: List<HistoryStore.Entry>,
        val exportedAt: Long,
        /** Accounts added to Cookies (addresses and names only: no passwords, pictures or sign-ins). */
        val accounts: JSONArray? = null,
    ) {
        val summary: String
            get() = buildList {
                if (settings != null) add("settings & look")
                if (shieldsOff != null && shieldsOff.length() > 0) add("${shieldsOff.length()} site Shields choices")
                if (bookmarks.isNotEmpty()) add("${bookmarks.size} bookmarks")
                if (history.isNotEmpty()) add("${history.size} history entries")
                if (accounts != null && accounts.length() > 0) add("${accounts.length()} accounts")
            }.joinToString(", ").ifEmpty { "nothing" }
    }

    fun build(
        settings: Settings,
        bookmarks: List<Bookmark>,
        history: List<HistoryStore.Entry>?,
        appVersion: String,
        includeBookmarks: Boolean = true,
        accounts: JSONArray? = null,
    ): String {
        val o = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("app", "Cookies $appVersion")
            .put("exportedAt", System.currentTimeMillis())
            .put("settings", settings.exportJson())
            .put("shieldsOff", settings.exportShieldsOff())
        if (includeBookmarks) o.put("bookmarks", BookmarkCodec.toJson(bookmarks))
        if (accounts != null && accounts.length() > 0) o.put("accounts", accounts)
        if (history != null) {
            o.put("history", JSONArray().apply {
                history.forEach { put(JSONObject().put("u", it.url).put("t", it.title).put("v", it.visits).put("l", it.lastVisit)) }
            })
        }
        return o.toString(2)
    }

    fun parse(text: String): Parsed {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: throw IllegalArgumentException("This file isn't a Cookies backup")
        if (o.optString("format") != FORMAT) throw IllegalArgumentException("This file isn't a Cookies backup")
        if (o.optInt("version", 0) > VERSION) throw IllegalArgumentException("This backup is from a newer version of Cookies. Update the app first.")
        val history = o.optJSONArray("history")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val h = arr.optJSONObject(i) ?: return@mapNotNull null
                val url = h.optString("u")
                if (!url.startsWith("http")) null else HistoryStore.Entry(url, h.optString("t"), h.optInt("v", 1), h.optLong("l"))
            }
        } ?: emptyList()
        return Parsed(
            settings = o.optJSONObject("settings"),
            shieldsOff = o.optJSONArray("shieldsOff"),
            bookmarks = o.optJSONArray("bookmarks")?.let { BookmarkCodec.fromJson(it) } ?: emptyList(),
            history = history,
            exportedAt = o.optLong("exportedAt"),
            accounts = o.optJSONArray("accounts"),
        )
    }
}
