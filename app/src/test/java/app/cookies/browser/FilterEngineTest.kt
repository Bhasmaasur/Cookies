package app.cookies.browser

import app.cookies.browser.shields.FilterEngine
import app.cookies.browser.shields.FilterRequest
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.shields.Verdict
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class FilterEngineTest {

    companion object {
        lateinit var real: FilterEngine

        @BeforeClass @JvmStatic
        fun load() {
            val t0 = System.nanoTime()
            real = FilterEngine()
            // The same lists the app loads by default: uBlock Origin's plus EasyList and EasyPrivacy.
            real.addLists(app.cookies.browser.shields.ShieldsManager.LISTS.map { File("src/main/assets/filters/${it.first}").readText() })
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("Loaded ${real.networkRules} network + ${real.cosmeticRules} cosmetic rules in $ms ms; ${real.debugStats()}")
        }

        fun req(url: String, page: String, type: Int = ResourceType.infer(url, null)) =
            FilterRequest(url, url.toHttpUrl().host, page, type)
    }

    private fun engine(vararg rules: String) = FilterEngine().apply { rules.forEach { addLine(it) }; freeze() }

    @Test fun blocksWellKnownAdsAndTrackers() {
        val blocked = listOf(
            "https://securepubads.g.doubleclick.net/tag/js/gpt.js" to "www.nytimes.com",
            "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js" to "example.com",
            "https://www.google-analytics.com/analytics.js" to "example.com",
            "https://www.googletagmanager.com/gtm.js?id=GTM-ABC123" to "example.com",
            "https://connect.facebook.net/en_US/fbevents.js" to "shop.example.org",
            "https://static.ads-twitter.com/uwt.js" to "example.com",
            "https://bat.bing.com/bat.js" to "example.com",
            "https://script.hotjar.com/modules.123.js" to "example.com",
        )
        for ((url, page) in blocked) {
            assertEquals("expected block: $url", Verdict.BLOCK, real.match(req(url, page)))
        }
    }

    @Test fun leavesOrdinaryContentAlone() {
        val fine = listOf(
            "https://en.wikipedia.org/static/images/footer/wikimedia.svg" to "en.wikipedia.org",
            "https://cdn.jsdelivr.net/npm/react@18/umd/react.production.min.js" to "example.com",
            "https://code.jquery.com/jquery-3.7.1.min.js" to "example.com",
            "https://fonts.gstatic.com/s/inter/v13/abc.woff2" to "example.com",
            "https://github.githubassets.com/assets/app.js" to "github.com",
            "https://www.bbc.co.uk/news/images/hero.jpg" to "www.bbc.co.uk",
            "https://i.ytimg.com/vi/abc/hqdefault.jpg" to "www.youtube.com",
        )
        for ((url, page) in fine) {
            assertTrue("expected allow: $url", real.match(req(url, page)) != Verdict.BLOCK)
        }
    }

    @Test fun matchingIsFast() {
        val urls = listOf(
            "https://www.example.com/assets/app.bundle.js", "https://img.example.com/photos/123/large.jpg",
            "https://securepubads.g.doubleclick.net/gampad/ads?iu=/1234/home&sz=300x250", "https://api.example.com/v1/feed?page=2",
            "https://cdn.example.net/static/css/main.css", "https://www.google-analytics.com/g/collect?v=2&tid=G-1",
        )
        repeat(2000) { real.match(req(urls[it % urls.size], "www.example.com")) } // warm up
        val n = 30_000
        val t0 = System.nanoTime()
        for (i in 0 until n) real.match(req(urls[i % urls.size], "www.example.com"))
        val usPer = (System.nanoTime() - t0) / 1000.0 / n
        println("Average match: %.1f µs".format(usPer))
        assertTrue("matching too slow: $usPer µs", usPer < 80)
    }

    @Test fun exceptionsOverrideBlocks() {
        val e = engine("||ads.example.com^", "@@||ads.example.com/allowed.js")
        assertEquals(Verdict.BLOCK, e.match(req("https://ads.example.com/x.js", "news.com")))
        assertEquals(Verdict.ALLOW, e.match(req("https://ads.example.com/allowed.js", "news.com")))
    }

    @Test fun importantBeatsExceptions() {
        val e = engine("||track.io^\$important", "@@||track.io^")
        assertEquals(Verdict.BLOCK, e.match(req("https://track.io/p.gif", "news.com")))
    }

    @Test fun thirdPartyAndDomainOptions() {
        val e = engine("||widgets.net^\$third-party", "/promo/*\$domain=shop.com|~sale.shop.com")
        assertEquals(Verdict.NONE, e.match(req("https://widgets.net/a.js", "widgets.net")))
        assertEquals(Verdict.NONE, e.match(req("https://cdn.widgets.net/a.js", "www.widgets.net")))
        assertEquals(Verdict.BLOCK, e.match(req("https://widgets.net/a.js", "blog.org")))
        assertEquals(Verdict.BLOCK, e.match(req("https://shop.com/promo/b.png", "www.shop.com")))
        assertEquals(Verdict.NONE, e.match(req("https://shop.com/promo/b.png", "sale.shop.com")))
        assertEquals(Verdict.NONE, e.match(req("https://other.com/promo/b.png", "other.com")))
    }

    @Test fun pathPatternsAndAnchors() {
        val e = engine("/banner/ads/*", "|https://evil.example/", "&ad_type=", "-ad-unit.")
        assertEquals(Verdict.BLOCK, e.match(req("https://site.com/banner/ads/1.png", "site.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://evil.example/x", "site.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://site.com/q?x=1&ad_type=video", "site.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://site.com/top-ad-unit.js", "site.com")))
        assertEquals(Verdict.NONE, e.match(req("https://site.com/headlines/a.png", "site.com")))
        assertEquals(Verdict.NONE, e.match(req("https://notevil.example/x", "site.com")))
    }

    @Test fun typeOptions() {
        val e = engine("||cdn.ads.com^\$script", "||pix.com^\$~image")
        assertEquals(Verdict.BLOCK, e.match(req("https://cdn.ads.com/a.js", "x.com")))
        assertEquals(Verdict.NONE, e.match(req("https://cdn.ads.com/a.png", "x.com")))
        assertEquals(Verdict.NONE, e.match(req("https://pix.com/a.gif", "x.com")))
        assertEquals(Verdict.BLOCK, e.match(req("https://pix.com/a.js", "x.com")))
    }

    @Test fun documentExceptionTurnsOffBlockingOnThatSite() {
        val e = engine("||ads.net^", "@@||trusted.org^\$document")
        assertEquals(Verdict.NONE, e.match(req("https://ads.net/a.js", "www.trusted.org")))
        assertEquals(Verdict.BLOCK, e.match(req("https://ads.net/a.js", "other.org")))
    }

    @Test fun unsupportedOptionsAreSkippedNotMisapplied() {
        val e = engine("||site.com^\$popup", "||site.com^\$csp=script-src 'none'", "/ads.js\$redirect=noopjs")
        assertEquals(Verdict.NONE, e.match(req("https://site.com/app.js", "site.com")))
        // uBO's redirect= still blocks the request (an empty reply stands in for uBO's harmless resource).
        assertEquals(Verdict.BLOCK, e.match(req("https://x.com/ads.js", "x.com")))
    }

    @Test fun cosmeticRules() {
        val e = engine("##.ad-banner", "news.com##.sponsored", "~news.com##.promo", "news.com#@#.ad-banner", "example.com#?#div:-abp-has(.ad)")
        assertTrue(e.genericCss().contains(".ad-banner{display:none!important}"))
        assertTrue(e.genericCss().contains(".promo{"))
        val site = e.siteCss("www.news.com")
        assertTrue(site.contains(".sponsored{display:none!important}"))
        assertTrue(site.contains(".ad-banner{display:revert!important}"))
        assertTrue(site.contains(".promo{display:revert!important}"))
        assertTrue(!e.genericCss().contains("abp-has"))
    }

    @Test fun realCosmeticListIsReasonable() {
        val css = real.genericCss()
        println("Generic cosmetic: ${real.genericSelectorCount()} selectors, ${css.length / 1024} KB")
        assertTrue(real.genericSelectorCount() > 1000)
    }
}
