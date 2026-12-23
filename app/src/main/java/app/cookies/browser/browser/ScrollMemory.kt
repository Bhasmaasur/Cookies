package app.cookies.browser.browser

/**
 * Where you were on each page of a tab, so Back (and Forward) can take you there again when the page
 * has to be built afresh: WebView keeps the pages you left only while it can (a site may opt out, and
 * older WebViews keep none), and sites that load their content as you scroll come back at the top.
 * A page restored as it was ("kept for Back") needs nothing: it never asks.
 */
class ScrollMemory(private val capacity: Int = 60, private val now: () -> Long = System::currentTimeMillis) {
    private val where = object : LinkedHashMap<String, Int>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?) = size > capacity
    }
    private var pending: Triple<String, Int, Long>? = null

    /** The page at [url] reports you're [y] pixels down. */
    @Synchronized fun remember(url: String, y: Int) {
        if (url.isBlank()) return
        if (y <= 0) where.remove(key(url)) else where[key(url)] = y
    }

    @Synchronized fun positionOf(url: String): Int = where[key(url)] ?: 0

    /** Back or Forward is about to open [url]: when it says hello, it's told where you were. */
    @Synchronized fun goingTo(url: String?) {
        val y = url?.let { where[key(it)] } ?: 0
        pending = if (url != null && y > 0) Triple(key(url), y, now()) else null
    }

    /**
     * The page at [url] has started (it says hello); [kept]: it came back as it was. Returns how far
     * down to take it, or null for nothing to do.
     */
    @Synchronized fun onHello(url: String, kept: Boolean): Int? {
        val p = pending ?: return null
        if (now() - p.third > 30_000) { pending = null; return null }
        if (p.first != key(url)) return null // a redirect or another page on the way: wait for the right one
        pending = null
        return if (kept) null else p.second
    }

    private fun key(url: String) = url.substringBefore('#')
}
