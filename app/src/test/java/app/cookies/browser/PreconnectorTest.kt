package app.cookies.browser

import app.cookies.browser.browser.Preconnector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Connections opened ahead of time: when, where, and never where they shouldn't be. */
class PreconnectorTest {
    private var clock = 0L
    private var tor = false
    private val opened = ArrayList<Pair<String, Boolean>>()
    private val p = Preconnector({ o, priv -> opened += o to priv }, { tor }, { host -> host.endsWith("doubleclick.net") }) { clock }

    @Test fun opensTheSitesOriginOnly() {
        assertTrue(p.warm("https://duckduckgo.com/?q=a", false))
        assertTrue(p.warm("http://example.org:8080/path?x=1", true))
        assertEquals(listOf("https://duckduckgo.com" to false, "http://example.org:8080" to true), opened)
    }

    @Test fun oncePerMinutePerSiteAndProfile() {
        assertTrue(p.warm("https://news.example/a", false))
        assertFalse(p.warm("https://news.example/b", false))
        assertTrue("a private tab has its own connections", p.warm("https://news.example/b", true))
        clock += 61_000
        assertTrue(p.warm("https://news.example/c", false))
    }

    @Test fun neverWithTorBlockedLocalOrSameSite() {
        tor = true
        assertFalse(p.warm("https://news.example/", false))
        tor = false
        assertFalse(p.warm("https://securepubads.g.doubleclick.net/x", false))
        assertFalse(p.warm("http://192.168.1.1/", false))
        assertFalse(p.warm("http://router.local/", false))
        assertFalse(p.warm("http://abcdefghijklmnop.onion/", false))
        assertFalse(p.warm("javascript:alert(1)", false))
        assertFalse("the page's own site is already connected", p.warm("https://news.example/next", false, fromPage = "https://news.example/story"))
        assertTrue(opened.isEmpty())
    }

    @Test fun publicNamesAndLocalDestinationsAreDistinct() {
        assertTrue(p.warm("https://faculty.example/", false))
        assertTrue(p.warm("https://cdn.example/", false))
        assertFalse(p.warm("https://printer/", false))
        assertFalse(p.warm("https://169.254.1.1/", false))
        assertFalse(p.warm("https://[::1]/", false))
    }

    @Test fun sixPerPageAtMost() {
        val page = "https://search.example/?q=x"
        val results = (1..9).map { p.warm("https://site$it.example/", false, fromPage = page) }
        assertEquals(6, results.count { it })
        assertTrue("a new page starts over", p.warm("https://site9.example/", false, fromPage = "https://search.example/?q=y"))
    }
}
