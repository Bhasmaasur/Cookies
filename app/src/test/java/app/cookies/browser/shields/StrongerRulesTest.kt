package app.cookies.browser.shields

import app.cookies.browser.FilterEngineTest.Companion.req
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Locale

/** What 2.4.0 reads that earlier versions passed over, compared rule by rule with Brave's engine and uBlock Origin. */
class StrongerRulesTest {
    @Before fun library() = Scriptlets.readFrom { File("src/main/assets/scriptlets/ubo.json").readText() }

    private fun lists(vararg rules: String) = FilterEngine().apply { addLists(listOf(rules.joinToString("\n"))) }

    @Test fun namesThatAreOnlyABeginning() {
        val e = lists("||adservice.google.", "||tin-dung-\$doc", "||www-shop.\$doc,to=~shop.example|~www-shop.example")
        assertEquals(Verdict.BLOCK, e.match(req("https://adservice.google.de/adsid/integrator.js", "news.example")))
        assertEquals(Verdict.NONE, e.match(req("https://service.google.de/x.js", "news.example")))
        assertTrue(e.blocksDocument("https://tin-dung-vay.top/", "tin-dung-vay.top"))
        assertTrue(e.blocksDocument("https://www-shop.top/", "www-shop.top"))
        assertFalse("the real one opens", e.blocksDocument("https://www-shop.example/", "www-shop.example"))
        // Whole names still work, with and without their "^".
        val whole = lists("||ads.example", "||track.example^")
        assertEquals(Verdict.BLOCK, whole.match(req("https://x.ads.example/a.js", "news.example")))
        assertEquals(Verdict.BLOCK, whole.match(req("https://track.example/a.js", "news.example")))
    }

    @Test fun anImportantRuleWinsOverAnException() {
        val e = lists("||tags.example^", "||tags.example/*/tc_\$script,important,domain=paper.example", "@@||tags.example^*/tc_\$script")
        assertEquals(Verdict.BLOCK, e.match(req("https://cdn.tags.example/a/tc_1.js", "paper.example", ResourceType.SCRIPT)))
        assertEquals(Verdict.ALLOW, e.match(req("https://cdn.tags.example/a/tc_1.js", "other.example", ResourceType.SCRIPT)))
    }

    @Test fun rulesForHowSomethingIsAsked() {
        val e = lists("||api.example/collect\$xhr,method=post", "||api.example/other\$method=~post")
        fun ask(url: String, how: String) = e.match(FilterRequest(url, "api.example", "news.example", ResourceType.XHR, how))
        assertEquals(Verdict.BLOCK, ask("https://api.example/collect", "post"))
        assertEquals(Verdict.NONE, ask("https://api.example/collect", "get"))
        assertEquals(Verdict.BLOCK, ask("https://api.example/other", "get"))
        assertEquals(Verdict.NONE, ask("https://api.example/other", "post"))
    }

    @Test fun aPageBlockedWithSomeOfItsKinds() {
        val e = lists("||fake.example^\$doc,frame,script")
        assertTrue(e.blocksDocument("https://fake.example/", "fake.example"))
        assertEquals(Verdict.BLOCK, e.match(req("https://fake.example/a.js", "news.example", ResourceType.SCRIPT)))
        assertEquals(Verdict.NONE, e.match(req("https://fake.example/a.png", "news.example", ResourceType.IMAGE)))
    }

    @Test fun whatAPageMayLoad() {
        val e = lists("||tv.example^\$csp=worker-src 'none'", "*\$csp=child-src 'none',domain=films.example", "@@||free.tv.example^\$csp", "||tv.example/live\$csp=script-src 'self'")
        assertEquals(listOf("worker-src 'none'"), e.policiesFor("https://www.tv.example/", "www.tv.example"))
        assertEquals(listOf("worker-src 'none'", "script-src 'self'"), e.policiesFor("https://tv.example/live", "tv.example"))
        assertEquals(listOf("child-src 'none'"), e.policiesFor("https://films.example/x", "films.example"))
        assertEquals(emptyList<String>(), e.policiesFor("https://free.tv.example/", "free.tv.example"))
        assertEquals(emptyList<String>(), e.policiesFor("https://news.example/", "news.example"))
        // It never blocks the page itself, or anything else.
        assertEquals(Verdict.NONE, e.match(req("https://tv.example/a.js", "tv.example")))
        assertTrue(Scriptlets.build(emptyList(), "_m", listOf("worker-src 'none'")).contains("Content-Security-Policy"))
    }

    @Test fun standInsAndWhereThereAreNone() {
        val e = lists(
            "||ads.example^", "||ads.example/player.js\$script,redirect-rule=noopjs", "||ads.example/ima.js\$script,redirect=google-ima.js",
            "@@||ads.example/player.js\$script,redirect-rule,domain=quiet.example",
        )
        fun stand(path: String, page: String) = e.redirectFor(req("https://ads.example/$path", page, ResourceType.SCRIPT))
        assertEquals("noopjs", stand("player.js", "news.example"))
        assertEquals("google-ima.js", stand("ima.js", "news.example"))
        assertNull(stand("player.js", "quiet.example"))
        assertNull(stand("other.js", "news.example"))
        assertEquals("an exception from a stand-in doesn't let the request through", Verdict.BLOCK, e.match(req("https://ads.example/player.js", "quiet.example", ResourceType.SCRIPT)))
    }

    @Test fun hidingForNamesThatChangeAndForNobody() {
        val e = lists(
            "/^www\\.films[0-9]{1,3}\\.xyz$/##.banner", "/(\\d{1,2})?songs(\\d{1,2})?\\.[a-z]{3,7}/##+js(nostif, ad)",
            "##.promo", "##.sponsor", "#@#.promo", "*##.everywhere", "paper.example##.promo",
        )
        assertTrue(".banner" in e.siteCss("www.films12.xyz"))
        assertFalse(".banner" in e.siteCss("www.films.xyz"))
        assertEquals(listOf("nostif, ad"), e.scriptletsFor("songs2.online"))
        val generic = e.genericCssFor("any.example", listOf("promo", "sponsor", "everywhere"), emptyList())
        assertTrue(".sponsor{" in generic && ".everywhere{" in generic)
        assertFalse("taken back everywhere", ".promo" in generic || ".promo" in e.siteCss("paper.example"))
    }

    @Test fun scriptletsForFramesInASitesPages() {
        val e = lists("paper.example>>##+js(trusted-click-element, .reject)", "paper.example##+js(set, a, 1)", "player.example##+js(set, b, 1)")
        assertEquals(listOf("set, b, 1", "trusted-click-element, .reject"), e.scriptletsFor("player.example", "www.paper.example"))
        assertEquals(listOf("set, a, 1"), e.scriptletsFor("www.paper.example"))
        assertEquals(listOf("set, b, 1"), e.scriptletsFor("player.example", "other.example"))
    }

    @Test fun listsByOthersCantUseWhatNeedsTrust() {
        val e = FilterEngine().apply { addLists(listOf("a.example##+js(trusted-set-cookie, x, y)"), listOf("b.example##+js(trusted-set-cookie, x, y)", "b.example##+js(set-cookie, x, 1)", "b.example##+js(rpnt, script, a, b)")) }
        assertEquals(1, e.scriptletsFor("a.example").size)
        assertEquals(listOf("set-cookie, x, 1"), e.scriptletsFor("b.example"))
        // The names kept back are the ones uBlock Origin keeps back.
        assertEquals(emptyList<String>(), Scriptlets.trustedNames().filterNot { Scriptlets.needsTrust(it) })
        assertEquals(emptyList<String>(), Scriptlets.TRUSTED.filterNot { it in Scriptlets.trustedNames() })
    }

    @Test fun argumentsAreReadAsUBlockOriginReadsThem() {
        assertEquals(listOf("a", "b, c", "d"), Scriptlets.parse("a, 'b, c', d"))
        assertEquals(listOf("x", "it's", "'"), Scriptlets.parse("x, 'it\\'s', '"))
        assertEquals(listOf("set", "a.b", ""), Scriptlets.parse("set, a.b, ''"))
        assertEquals(listOf("aeld", "", "/a\\/b/"), Scriptlets.parse("aeld, , /a\\/b/"))
        assertEquals(emptyList<String>(), Scriptlets.parse(""))
    }

    @Test fun linksThatOnlyPassYouOn() {
        fun to(steps: String, url: String) = LinkGuard.follow(steps, url)
        assertEquals("https://example.com/a?b=1", to("?u", "https://l.site.example/?u=https%3A%2F%2Fexample.com%2Fa%3Fb%3D1&h=x"))
        assertEquals("https://example.com/", to("?to -base64", "https://s.example/go?to=aHR0cHM6Ly9leGFtcGxlLmNvbS8"))
        assertEquals("https://example.com/x", to("&1", "https://jump.example/?https%3A%2F%2Fexample.com%2Fx"))
        assertEquals("https://cdn.example/a.mp3", to("/redirect\\.mp3\\/(.*?\\.mp3)/ +https", "https://pod.example/redirect.mp3/cdn.example/a.mp3?x"))
        assertNull(to("?u", "https://l.site.example/?v=1"))
        assertNull("not an address", to("?u", "https://l.site.example/?u=javascript:alert(1)"))
        assertNull("a step nobody knows", to("?u -rot13", "https://l.site.example/?u=https%3A%2F%2Fexample.com"))
        val guard = LinkGuard("[]", "[]").apply { rules = { url, _ -> if ("l.site.example" in url) listOf("?u") else emptyList() } }
        assertEquals("https://example.com/a", guard.instead("https://l.site.example/?u=https%3A%2F%2Fexample.com%2Fa", "www.site.example"))
        assertEquals("https://other.example/?u=https%3A%2F%2Fexample.com", guard.instead("https://other.example/?u=https%3A%2F%2Fexample.com", "x.example"))
    }

    @Test fun addedListsForYourLanguageAndCountry() {
        fun ids(vararg tags: String, chosen: Map<String, Boolean> = emptyMap()) = Topic.on(chosen, tags.map { Locale.forLanguageTag(it) }).map { it.id }
        assertEquals(listOf("app-banners"), ids("en-US"))
        assertEquals(listOf("app-banners", "in"), ids("en-IN"))
        assertEquals(listOf("app-banners", "in"), ids("hi"))
        assertEquals(listOf("app-banners", "de", "tr"), ids("de-AT", "tr-TR"))
        assertEquals(listOf("yt-shorts"), ids("en-IN", chosen = mapOf("in" to false, "app-banners" to false, "yt-shorts" to true)))
        assertEquals("each once", Topic.ALL.size, Topic.ALL.map { it.id }.toSet().size)
        assertTrue(Topic.ALL.flatMap { it.files }.all { it.second.startsWith("https://") })
    }

    @Test fun ownListsKeepOnlyRealAddresses() {
        val lists = OwnList.read("1 https://example.com/list.txt\n0 https://a.example/b.txt\n1 http://plain.example/x.txt\nrubbish\n1 https://example.com/list.txt")
        assertEquals(listOf("https://example.com/list.txt" to true, "https://a.example/b.txt" to false), lists.map { it.url to it.on })
        assertEquals("1 https://example.com/list.txt\n0 https://a.example/b.txt", OwnList.write(lists))
        assertFalse(OwnList.isAddress("https://nowhere"))
    }

    @Test fun theListsThatCameWithTheAppDoSomething() {
        val dir = File("src/main/assets/filters")
        val e = FilterEngine().apply { addLists(emptyList(), Topic.KINDS.flatMap { it.files }.map { File(dir, it.first) }.filter { it.exists() }.map { it.readText() }) }
        assertTrue(e.genericSelectorCount() > 100)
        assertTrue(e.siteCss("m.youtube.com").contains("shorts"))
        assertTrue(e.siteCss("m.youtube.com").contains("related-items"))
        assertEquals(5, Topic.KINDS.count { File(dir, it.files.first().first).exists() })
    }
}
