package app.cookies.browser

import app.cookies.browser.FilterEngineTest.Companion.req
import app.cookies.browser.shields.FilterEngine
import app.cookies.browser.shields.PageScripts
import app.cookies.browser.shields.Scriptlets
import app.cookies.browser.shields.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** uBlock Origin syntax: preprocessor, badfilter, regex rules, to=/denyallow=, $doc, procedural and scriptlets. */
class UboSyntaxTest {
    @org.junit.Before fun library() = app.cookies.browser.shields.Scriptlets.readFrom { File("src/main/assets/scriptlets/ubo.json").readText() }


    private fun lists(vararg texts: String) = FilterEngine().apply { addLists(texts.toList()) }

    @Test fun preprocessorKeepsMobileChromiumBlocks() {
        val e = lists(
            """
            !#if env_mobile
            ||mobile-ads.com^
            !#endif
            !#if env_firefox
            ||firefox-only.com^
            !#else
            ||not-firefox.com^
            !#endif
            !#if !env_chromium
            ||not-chrome.com^
            !#endif
            """.trimIndent(),
        )
        assertEquals(Verdict.BLOCK, e.match(req("https://mobile-ads.com/a.js", "x.com")))
        assertEquals(Verdict.NONE, e.match(req("https://firefox-only.com/a.js", "x.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://not-firefox.com/a.js", "x.com")))
        assertEquals(Verdict.NONE, e.match(req("https://not-chrome.com/a.js", "x.com")))
    }

    @Test fun badfilterCancelsARuleFromAnotherList() {
        val e = lists("||tracker.com^\$3p", "||tracker.com^\$3p,badfilter")
        assertEquals(Verdict.NONE, e.match(req("https://tracker.com/t.js", "x.com")))
    }

    @Test fun regexRulesToAndDenyallow() {
        val e = lists(
            """
            /^https:\/\/[a-z]{8}\.xyz\/[a-z0-9]{10}\.js${'$'}/${'$'}script
            *${'$'}script,3p,denyallow=cdn.com|good.com,domain=news.com
            ||cdn.example^${'$'}to=ads.example
            """.trimIndent(),
        )
        assertEquals(Verdict.BLOCK, e.match(req("https://abcdefgh.xyz/0123456789.js", "x.com")))
        assertEquals(Verdict.NONE, e.match(req("https://abcdefgh.xyz/short.js", "x.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://evil.net/a.js", "news.com")))
        assertEquals(Verdict.NONE, e.match(req("https://cdn.com/lib.js", "news.com")))
        assertEquals(Verdict.NONE, e.match(req("https://evil.net/a.js", "other.com")))
    }

    @Test fun regexLiterals() {
        assertEquals(".com/ads/banner", app.cookies.browser.shields.requiredLiteral("^https?:\\/\\/[a-z]+\\.com\\/ads\\/banner[0-9]*\\.js"))
        assertEquals(null, app.cookies.browser.shields.requiredLiteral("(foo|bar)baz"))
        assertEquals("track", app.cookies.browser.shields.requiredLiteral("x?track(ing)?\\d+"))
    }

    @Test fun documentRulesBlockWholePages() {
        val e = lists("||scam-site.com^\$doc", "||malware.net^\$all", "@@||ok.scam-site.com^\$doc")
        assertTrue(e.blocksDocument("https://scam-site.com/login", "scam-site.com"))
        assertTrue(e.blocksDocument("https://www.malware.net/", "www.malware.net"))
        assertFalse(e.blocksDocument("https://ok.scam-site.com/", "ok.scam-site.com"))
        assertFalse(e.blocksDocument("https://news.com/", "news.com"))
    }

    @Test fun proceduralStyleAndScriptlets() {
        val e = lists(
            """
            news.com##div.card:has-text(Sponsored)
            news.com#?#.post:upward(2)
            news.com##.sticky-ad:style(height: 0 !important)
            news.com##+js(set-constant, ads.enabled, false)
            news.com##+js(aopr, adblockDetector)
            news.com#@#+js(aopr, adblockDetector)
            google.*##+js(nostif, adblock)
            ##+js(set, everywhere, true)
            """.trimIndent(),
        )
        val proc = e.proceduralFor("www.news.com")
        assertTrue(proc.contains("div.card:has-text(Sponsored)"))
        assertTrue(proc.contains(".post:upward(2)"))
        assertTrue(e.siteCss("news.com").contains(".sticky-ad{height: 0!important}"))
        assertEquals(listOf("set-constant, ads.enabled, false"), e.scriptletsFor("news.com"))
        assertEquals(listOf("nostif, adblock"), e.scriptletsFor("www.google.co.uk"))
        assertTrue(e.scriptletsFor("other.com").isEmpty())
    }

    @Test fun scriptletArgumentsAndScript() {
        assertEquals(listOf("set-constant", "a.b", "false"), Scriptlets.parse("set-constant, a.b, false"))
        assertEquals(listOf("rmnt", "script", "/x,y/"), Scriptlets.parse("rmnt, script, /x\\,y/"))
        assertEquals(listOf("aeld", "click", "it's"), Scriptlets.parse("aeld, click, \"it's\""))
        assertEquals("", Scriptlets.build(listOf("some-unknown-scriptlet, x")))
        val js = Scriptlets.build(
            listOf(
                "set, a.b, false", "aopr, x", "aopw, y", "acs, document.write, ad", "nostif, ad, 1000", "nosiif, ad", "aeld, click, pop",
                "no-fetch-if, ads", "no-xhr-if, ads", "nowoif", "noeval-if, ad", "ra, onclick, a", "rc, ad, div", "rmnt, script, ad",
                "rpnt, script, ad, x", "nano-sib", "nano-stb, ad, *, 0.02", "json-prune, ads", "json-prune-fetch-response, ads, , propsToMatch, url:/x/",
                "json-prune-xhr-response, ads", "set-local-storage-item, k, true", "set-cookie, c, 1", "remove-cookie, c", "nowebrtc", "set-attr, a, target, _self",
                "nobab", "popads-dummy",
            ),
        )
        assertTrue(js.contains("function setConstantFn("))
        assertTrue(js.contains("[setConstant,[\"a.b\",\"false\"]]"))
        // Written out so the build can check it with Node.
        File("build/js-check").mkdirs()
        File("build/js-check/scriptlets.js").writeText(js)
        File("build/js-check/page.js").writeText(
            PageScripts.documentStart(PageScripts.Options("_b", listOf("a.com"), emptyList(), ".ad{display:none}", true, true, true, 7)),
        )
    }
}
