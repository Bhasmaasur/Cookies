package app.cookies.browser.shields

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A page a site sends you on to is only stopped when its host is an ad server. A path rule meant
 * for the files pages load (/ads/, -banner-) used to stop ordinary articles too, which then never
 * loaded ("Blocked a redirect to an ad").
 */
class HostRuleTest {
    private fun engine(vararg rules: String) = FilterEngine().apply { rules.forEach { addLine(it) }; freeze() }
    private fun req(url: String, page: String = "news.example") =
        FilterRequest(url, java.net.URI(url).host, page, ResourceType.SUBDOCUMENT)

    @Test fun pathRulesDontStopPages() {
        val e = engine("/ads/", "-banner-", "||adserver.example^")
        val article = req("https://magazine.example/ads/how-we-choose-them")
        assertTrue("still blocked as a file", e.shouldBlock(article))
        assertFalse("but not as a page", e.blocksHost(article))
        assertTrue(e.blocksHost(req("https://adserver.example/click?id=1")))
        assertTrue("subdomains of an ad host too", e.blocksHost(req("https://eu.adserver.example/x")))
    }

    @Test fun exceptionsStillWin() {
        val e = engine("||tracker.example^", "@@||tracker.example/landing^")
        assertFalse(e.blocksHost(req("https://tracker.example/landing")))
        assertTrue(e.blocksHost(req("https://tracker.example/pixel")))
    }

    @Test fun bigDomainListsCount() {
        val e = FilterEngine().apply {
            addDomainList(java.io.BufferedReader(java.io.StringReader("||popads.example^\n")))
            freeze()
        }
        assertTrue(e.blocksHost(req("https://popads.example/go")))
        assertFalse(e.blocksHost(req("https://news.example/story")))
    }
}
