package app.cookies.browser

import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.downloads.ContentDisposition
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAndMediaTest {
    private val ddg = SearchEngine.DUCKDUCKGO

    @Test fun addressBarInput() {
        assertEquals("https://example.com", UrlUtils.fromInput("example.com", ddg))
        assertEquals("https://news.ycombinator.com/item?id=1", UrlUtils.fromInput("news.ycombinator.com/item?id=1", ddg))
        assertEquals("http://neverssl.com", UrlUtils.fromInput("http://neverssl.com", ddg))
        assertEquals("http://localhost:8080/x", UrlUtils.fromInput("localhost:8080/x", ddg))
        assertEquals("http://192.168.1.1", UrlUtils.fromInput("192.168.1.1", ddg))
        assertEquals("http://printer.local/status", UrlUtils.fromInput("printer.local/status", ddg))
        assertEquals("https://duckduckgo.com/?q=best+hiking+boots", UrlUtils.fromInput("best hiking boots", ddg))
        assertEquals("https://duckduckgo.com/?q=kotlin", UrlUtils.fromInput("kotlin", ddg))
        assertTrue(UrlUtils.fromInput("javascript:alert(1)", ddg).startsWith("https://duckduckgo.com/?q="))
        assertTrue(UrlUtils.fromInput("file:///etc/hosts", ddg).startsWith("https://duckduckgo.com/?q="))
    }

    @Test fun httpsUpgradeRules() {
        assertTrue(UrlUtils.canUpgrade("http://example.com/page"))
        assertFalse(UrlUtils.canUpgrade("https://example.com"))
        assertFalse(UrlUtils.canUpgrade("http://192.168.1.1/"))
        assertFalse(UrlUtils.canUpgrade("http://printer.local/"))
        assertFalse(UrlUtils.canUpgrade("http://example.com:8080/"))
        assertEquals("https://example.com/a?b=1", UrlUtils.upgrade("http://example.com/a?b=1"))
    }

    @Test fun onionAddresses() {
        val onion = "duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion"
        assertEquals("http://$onion", UrlUtils.fromInput(onion, SearchEngine.DUCKDUCKGO))
        assertEquals("http://$onion/search?q=x", UrlUtils.fromInput("$onion/search?q=x", SearchEngine.DUCKDUCKGO))
        assertEquals("https://example.com", UrlUtils.fromInput("example.com", SearchEngine.DUCKDUCKGO))
        assertTrue(UrlUtils.isOnion(onion))
        assertTrue(UrlUtils.isOnion("WWW.Example.ONION."))
        assertFalse(UrlUtils.isOnion("onion.example.com"))
        assertFalse(UrlUtils.canUpgrade("http://$onion/"))
        assertEquals(45, app.cookies.browser.tor.TorManager.parseProgress("NOTICE BOOTSTRAP PROGRESS=45 TAG=loading_descriptors SUMMARY=\"Loading\""))
        assertNull(app.cookies.browser.tor.TorManager.parseProgress(null))
    }

    @Test fun userAgents() {
        val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/AP1A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.0.0 Mobile Safari/537.36"
        // As Chrome, Brave and the rest send it: no phone, build or exact version.
        val same = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        assertEquals(same, UrlUtils.cleanUserAgent(ua))
        assertEquals(same, UrlUtils.cleanUserAgent(ua.replace("131.0.0.0", "131.0.6778.260").replace("Pixel 8 Build/AP1A", "23127PN0CC Build/AQ3A.240627.003")))
        assertEquals("a tablet has no \"Mobile\"", same.replace(" Mobile", ""), UrlUtils.cleanUserAgent(ua.replace(" Mobile", "")))
        assertEquals("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36", UrlUtils.desktopUserAgent(ua))
    }

    @Test fun redditSearches() {
        val url = "https://www.reddit.com/search/?q=best+phone+2026"
        assertEquals("best phone 2026", UrlUtils.redditQuery(url))
        assertEquals("best phone 2026", UrlUtils.redditQuery("https://www.reddit.com/r/Android/search/?q=best+phone+2026&type=posts"))
        assertNull(UrlUtils.redditQuery("https://www.reddit.com/r/Android/"))
        assertNull(UrlUtils.redditQuery("https://www.google.com/search?q=x"))
        assertFalse(UrlUtils.isReddit("https://notreddit.com/"))
        // What Reddit's check adds to the address goes; the search stays.
        assertEquals("https://www.reddit.com/search/?q=a%20b", UrlUtils.withoutRedditCheck("https://www.reddit.com/search/?q=a%20b&solution=12&js_challenge=1&token=abc&jsc_orig_r="))
        assertEquals(url, UrlUtils.withoutRedditCheck(url))
    }

    @Test fun desktopAddresses() {
        assertEquals("https://en.wikipedia.org/wiki/Cookie", UrlUtils.desktopUrl("https://en.m.wikipedia.org/wiki/Cookie"))
        assertEquals("https://facebook.com/x?y=1", UrlUtils.desktopUrl("https://m.facebook.com/x?y=1"))
        assertEquals("https://example.com/m.html", UrlUtils.desktopUrl("https://example.com/m.html"))
        assertEquals("https://m.com/", UrlUtils.desktopUrl("https://m.com/"))
        assertEquals("https://www.reddit.com/", UrlUtils.desktopUrl("https://www.reddit.com/"))
    }

    @Test fun findsUrlInSharedText() {
        assertEquals("https://x.com/a/b?c=1", UrlUtils.firstUrlIn("look at this https://x.com/a/b?c=1."))
        assertNull(UrlUtils.firstUrlIn("no links here"))
    }

    @Test fun mediaDetection() {
        assertEquals(MediaKind.VIDEO, MediaDetector.classify("https://cdn.site.com/v/clip.mp4?token=1"))
        assertEquals(MediaKind.STREAM, MediaDetector.classify("https://cdn.site.com/live/master.m3u8"))
        assertEquals(MediaKind.AUDIO, MediaDetector.classify("https://pod.site.com/ep1.mp3"))
        assertEquals(MediaKind.VIDEO, MediaDetector.classify("https://x.com/play", "video/webm"))
        assertNull(MediaDetector.classify("https://cdn.site.com/seg-001.ts"))
        assertNull(MediaDetector.classify("blob:https://site.com/123"))
        assertNull(MediaDetector.classify("https://site.com/app.js"))
        assertEquals("My Video Title.mp4", MediaDetector.fileNameFor("https://x.com/a.mp4", MediaKind.VIDEO, "My Video: Title"))
        assertEquals("clip.webm", MediaDetector.fileNameFor("https://x.com/v/clip.webm?x=1", MediaKind.VIDEO, ""))
    }

    @Test fun contentDisposition() {
        assertEquals("résumé.pdf", ContentDisposition.fileName("attachment; filename*=UTF-8''r%C3%A9sum%C3%A9.pdf"))
        assertEquals("a b.zip", ContentDisposition.fileName("attachment; filename=\"a b.zip\""))
        assertEquals("evil.sh", ContentDisposition.fileName("attachment; filename=\"../../evil.sh\""))
        assertNull(ContentDisposition.fileName(null))
    }

    @Test fun everySearchEngineMakesASafeSearchAddress() {
        for (e in SearchEngine.entries) {
            val url = e.searchUrl("cats & dogs?")
            assertTrue("${e.name}: $url", url.startsWith("https://"))
            assertTrue("${e.name} encodes the query: $url", url.contains("cats+%26+dogs%3F"))
            assertTrue("${e.name} home matches", UrlUtils.host(url).endsWith(e.home.removePrefix("www.")))
            if (e.deep) assertTrue("${e.name} explains itself", e.about.isNotBlank())
        }
    }
}
