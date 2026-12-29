package app.cookies.browser

import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.SearchSuggest
import app.cookies.browser.shields.FilterEngine
import app.cookies.browser.shields.FilterRequest
import app.cookies.browser.shields.PageScripts
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.shields.ShieldsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Regression tests for 1.12: page-script size, selective generic hiding, quick start, suggestions. */
class SpeedAndStabilityTest {

    companion object {
        lateinit var real: FilterEngine

        @BeforeClass @JvmStatic
        fun load() {
            real = FilterEngine()
            real.addLists(ShieldsManager.LISTS.filter { !it.first.startsWith("hagezi-") && it.first != "peter-lowe.txt" }
                .map { File("src/main/assets/filters/${it.first}").readText() })
        }
    }

    private fun engine(vararg rules: String) = FilterEngine().apply { rules.forEach { addLine(it) }; freeze() }

    @Test fun pageScriptNoLongerCarriesEveryGenericRule() {
        // 1.11 put all ~14,000 generic selectors into the script every page and frame parsed: 565 KB.
        val js = PageScripts.documentStart(
            PageScripts.Options("_abcdefghij", listOf("example.org"), emptyList(), "", true, true, true, 42),
        )
        // 1.11 put 565 KB of generic rules into every page; the script itself stays small (passwords,
        // downloads through the page, autoplay, touch and hold and room for the bar at the bottom included).
        assertTrue("script is ${js.length / 1024} KB", js.length < 64_000)
        assertTrue(js.contains("function survey()"))
        File("build").mkdirs()
        File("build/cookies-page-script.js").writeText(js)
        // With the password manager's part, for tools/page-script-tests/passwords-test.js.
        val withPasswords = PageScripts.documentStart(
            PageScripts.Options("_abcdefghij", listOf("example.org"), emptyList(), "", true, true, true, 42, passwords = true),
        )
        assertTrue(withPasswords.contains("pwfill:"))
        assertTrue(!js.contains("pwfill:") || js.contains("&& false"))
        assertTrue("script is ${withPasswords.length / 1024} KB", withPasswords.length < 64_500)
        File("build/cookies-page-script-passwords.js").writeText(withPasswords)
        // The standard script includes playback support for audible media.
        assertTrue(js.contains("function sounding()"))
        assertFalse(js.contains("if (BG)"))
        // With the part about ad-blocker walls on, for tools/page-script-tests/adwall-test.js.
        File("build/cookies-page-script-walls.js").writeText(PageScripts.documentStart(
            PageScripts.Options("_abcdefghij", listOf("example.org"), emptyList(), "", true, true, true, 42, adWalls = true),
        ))
        // With the lists of exceptions as they are in the app, for tools/page-script-tests/guard-test.js.
        File("build/cookies-page-script-guard.js").writeText(PageScripts.documentStart(
            PageScripts.Options(
                "_abcdefghij", listOf("example.org"), emptyList(), "", true, true, true, 42,
                homeHosts = app.cookies.browser.security.HomeNet.trusted(File("src/main/assets/filters/brave-localhost.txt").readText()),
                trueCanvas = ShieldsManager.exactPlaces(File("src/main/assets/filters/brave-webcompat.json").readText()),
            ),
        ))
        // On a protected site (banking), for tools/page-script-tests/banking-test.js.
        File("build/cookies-page-script-bank.js").writeText(PageScripts.documentStart(
            PageScripts.Options("_abcdefghij", listOf("example.org"), emptyList(), "", true, true, true, 42, adWalls = true, passwords = true, safeHosts = listOf("bank.example")),
        ))
        File("build/cookies-quiet.js").writeText(PageScripts.quiet("_abcdefghij_q"))
        // Shipped without comments or indentation; the code itself is untouched.
        assertFalse(js.lines().any { it.startsWith(" ") || it.startsWith("//") })
        assertEquals("a\nb();\nc", PageScripts.compact("  a\n  // note\n\n    b();\n c  "))
    }

    @Test fun genericHidingGoesOnlyWhereItsClassOrIdIs() {
        val e = engine(
            "##.ad-banner", "###sponsor > div", "##a[href^=\"https://ads.example/\"]", "##.a, .b",
            "news.com#@#.ad-banner", "~shop.com##.promo", "@@||quiet.org^\$generichide",
        )
        assertEquals(".ad-banner", e.genericKey(".ad-banner"))
        assertEquals("#sponsor", e.genericKey("#sponsor > div"))
        assertEquals(null, e.genericKey("a[href^=\"x\"]"))
        assertEquals(null, e.genericKey(".a, .b"))

        val css = e.genericCssFor("other.com", listOf("ad-banner", "unrelated"), listOf("sponsor"))
        assertTrue(css.contains(".ad-banner{display:none!important}"))
        assertTrue(css.contains("#sponsor > div{display:none!important}"))
        assertFalse(css.contains("promo"))
        assertEquals("", e.genericCssFor("other.com", listOf("nothing-here"), emptyList()))

        // Exceptions: news.com un-hides .ad-banner; shop.com is excluded from .promo.
        assertFalse(e.genericCssFor("www.news.com", listOf("ad-banner"), emptyList()).contains(".ad-banner"))
        assertTrue(e.genericCssFor("blog.com", listOf("promo"), emptyList()).contains(".promo"))
        assertEquals("", e.genericCssFor("shop.com", listOf("promo"), emptyList()))

        // Highly generic rules go to every page up front, lists included; $generichide turns all of it off.
        val high = e.highGenericCss("other.com")
        assertTrue(high.contains("a[href^=\"https://ads.example/\"]"))
        assertTrue(high.contains(".a, .b"))
        assertEquals("", e.highGenericCss("www.quiet.org"))
        assertEquals("", e.genericCssFor("quiet.org", listOf("ad-banner"), emptyList()))
    }

    @Test fun realListsAreMostlyKeyedByClassOrId() {
        val (high, keyed) = real.genericSplit()
        assertTrue("high=$high keyed=$keyed", keyed > 10_000 && high in 1..2_000)
        assertTrue(real.highGenericCss("example.com").length < 120_000)
        val css = real.genericCssFor("example.com", listOf("adsbygoogle", "ad-banner", "sponsored-post"), listOf("ad-container"))
        assertTrue(css.isNotEmpty())
    }

    @Test fun quickStartHostListBlocksTheSameHosts() {
        val full = FilterEngine()
        full.addDomainList("||ads.example.net^\n||tracker.example.org^\n".reader().buffered())
        full.freeze()
        val quick = FilterEngine()
        quick.loadPlainHostHashes(full.plainHostHashes())
        for (u in listOf("https://ads.example.net/x.js", "https://cdn.tracker.example.org/p.gif")) {
            val h = okhttp3.HttpUrl.Companion.run { u.toHttpUrlOrNull()!!.host }
            assertTrue(u, quick.shouldBlock(FilterRequest(u, h, "news.com", ResourceType.infer(u, null))))
        }
        assertFalse(quick.shouldBlock(FilterRequest("https://example.com/a.js", "example.com", "news.com", ResourceType.SCRIPT)))

        // Hosts an exception rule mentions are left alone by the quick rules (they don't carry exceptions).
        val withExceptions = FilterEngine()
        withExceptions.addLists(listOf("||cdn.example.net^\n||ads.example.net^\n@@||cdn.example.net^\$script,domain=shop.com\n@@||safe.org^\$document"))
        val quick2 = FilterEngine()
        quick2.loadPlainHostHashes(withExceptions.plainHostHashes(), withExceptions.exceptionHostHashes())
        assertFalse(quick2.shouldBlock(FilterRequest("https://cdn.example.net/lib.js", "cdn.example.net", "shop.com", ResourceType.SCRIPT)))
        assertFalse(quick2.shouldBlock(FilterRequest("https://ads.example.net/x.js", "ads.example.net", "www.safe.org", ResourceType.SCRIPT)))
        assertTrue(quick2.shouldBlock(FilterRequest("https://ads.example.net/x.js", "ads.example.net", "news.com", ResourceType.SCRIPT)))
    }

    @Test fun readsSearchSuggestionsFromEveryEngineFormat() {
        assertEquals(listOf("kotlin", "kotlin flow"), SearchSuggest.parse("""["kot",["kotlin","kotlin flow"]]"""))
        assertEquals(listOf("cats", "cats and dogs"), SearchSuggest.parse("""[{"phrase":"cats"},{"phrase":"cats and dogs"}]"""))
        assertEquals(listOf("pizza near me"), SearchSuggest.parse("""{"suggestions":[{"text":"pizza near me"}]}"""))
        assertEquals(listOf("a", "b"), SearchSuggest.parse("""["q",["a","a","b",""],[],{}]"""))
        assertEquals(emptyList<String>(), SearchSuggest.parse("<html>blocked</html>"))
        assertEquals(3, SearchSuggest.parse("""["q",["1","2","3","4","5"]]""", limit = 3).size)
        assertTrue(SearchSuggest.worthAsking("best hiking boots"))
        assertFalse(SearchSuggest.worthAsking("example.com"))
        assertFalse(SearchSuggest.worthAsking("https://example.com/a b"))
        assertTrue("from the first letter", SearchSuggest.worthAsking("a"))
        assertFalse(SearchSuggest.worthAsking(" "))
        assertTrue(SearchEngine.DUCKDUCKGO.suggestUrl("a b")!!.startsWith("https://duckduckgo.com/ac/?q=a+b"))
        assertEquals(null, SearchEngine.MARGINALIA.suggestUrl("x"))
    }
}
