package app.cookies.browser

import app.cookies.browser.shields.FilterRequest
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.shields.Scriptlets
import app.cookies.browser.shields.Verdict
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * YouTube plays with Shields up: nothing its player, video servers or bot check need is blocked
 * by any list, and the scriptlets the lists run on it are written out for
 * tools/page-script-tests/youtube-test.js, which runs them in a simulated watch page.
 */
class YouTubeTest {
    @org.junit.Before fun library() = app.cookies.browser.shields.Scriptlets.readFrom { File("src/main/assets/scriptlets/ubo.json").readText() }

    companion object {
        @BeforeClass @JvmStatic fun load() = SignInTest.load()
    }

    private val needed = listOf(
        "https://m.youtube.com/s/player/a1b2c3d4/player-plasma-ias-phone-en_US.vflset/base.js" to ResourceType.SCRIPT,
        "https://m.youtube.com/s/_/ytmweb/_/js/k=ytmweb.base_main.en_US.abc/am=xyz/rs=abc" to ResourceType.SCRIPT,
        "https://m.youtube.com/youtubei/v1/player?prettyPrint=false" to ResourceType.XHR,
        "https://m.youtube.com/youtubei/v1/next?prettyPrint=false" to ResourceType.XHR,
        "https://m.youtube.com/youtubei/v1/att/get?prettyPrint=false" to ResourceType.XHR,
        "https://rr3---sn-ci5gup-qxae.googlevideo.com/videoplayback?expire=1&ei=x&id=o-abc&itag=18&source=youtube&mime=video%2Fmp4&pot=abc" to ResourceType.XHR,
        "https://rr3---sn-ci5gup-qxae.googlevideo.com/videoplayback?expire=1&ei=x&id=o-abc&itag=18&source=youtube&mime=video%2Fmp4" to ResourceType.MEDIA,
        "https://rr3---sn-ci5gup-qxae.googlevideo.com/initplayback?source=youtube&oeis=1" to ResourceType.XHR,
        "https://jnn-pa.googleapis.com/\$rpc/google.internal.waa.v1.Waa/Create" to ResourceType.XHR,
        "https://jnn-pa.googleapis.com/\$rpc/google.internal.waa.v1.Waa/GenerateIT" to ResourceType.XHR,
        "https://www.google.com/js/th/abcDEF123.js" to ResourceType.SCRIPT,
        "https://www.youtube.com/s/desktop/abc/jsbin/www-tampering.vflset/www-tampering.js" to ResourceType.SCRIPT,
        "https://www.youtube.com/generate_204?abc" to ResourceType.XHR,
        "https://i.ytimg.com/vi/abc/hqdefault.jpg" to ResourceType.IMAGE,
        "https://yt3.ggpht.com/abc=s88" to ResourceType.IMAGE,
        "https://www.youtube.com/iframe_api" to ResourceType.SCRIPT,
        "https://www.youtube.com/s/player/a1b2c3d4/www-widgetapi.vflset/www-widgetapi.js" to ResourceType.SCRIPT,
        "https://www.youtube.com/embed/abc" to ResourceType.SUBDOCUMENT,
        "https://www.youtube-nocookie.com/embed/abc" to ResourceType.SUBDOCUMENT,
    )

    @Test fun playerVideoAndBotCheckAreNeverBlocked() {
        val blocked = needed.flatMap { (u, t) -> listOf("m.youtube.com", "www.youtube.com", "news.example.com").map { p -> Triple(u, t, p) } }
            .filter { (u, t, p) -> SignInTest.shields.match(FilterRequest(u, u.toHttpUrl().host, p, t)) == Verdict.BLOCK }
        assertTrue("blocked:\n" + blocked.joinToString("\n") { "${it.third}: ${it.first}" }, blocked.isEmpty())
    }

    @Test fun adsAreStillBlocked() {
        for (u in listOf("https://www.youtube.com/api/stats/ads?ver=2", "https://www.youtube.com/pagead/viewthroughconversion/123",
            "https://googleads.g.doubleclick.net/pagead/id")) {
            assertEquals(u, Verdict.BLOCK, SignInTest.shields.match(FilterRequest(u, u.toHttpUrl().host, "m.youtube.com", ResourceType.XHR)))
        }
    }

    @Test fun braveSearchsOwnAdIsInTheLists() {
        val calls = SignInTest.shields.scriptletsFor("search.brave.com").filter { it.startsWith("cookies-hide-promo") }
        assertEquals(1, calls.size)
        assertTrue(SignInTest.shields.scriptletsFor("brave.com").none { it.startsWith("cookies-hide-promo") })
        File("build").mkdirs()
        File("build/cookies-scriptlets-brave.js").writeText(Scriptlets.build(calls))
    }

    @Test fun writesYouTubesScriptletsForPageTests() {
        File("build").mkdirs()
        for (h in listOf("m.youtube.com", "www.youtube.com")) {
            val calls = SignInTest.shields.scriptletsFor(h)
            assertTrue("$h has scriptlets", calls.isNotEmpty())
            File("build/cookies-scriptlets-$h.js").writeText(Scriptlets.build(calls))
        }
        assertTrue(SignInTest.shields.scriptletsFor("m.youtube.com").any { it.contains("json:\"visible\"") })
    }
}
