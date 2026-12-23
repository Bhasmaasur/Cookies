package app.cookies.browser.shields

import android.net.Uri
import android.webkit.WebResourceRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException

/** Sites that look for ad blockers: what blocked requests answer, the stand-ins, and the lists' own rules. */
@RunWith(RobolectricTestRunner::class)
class AdWallTest {
    private fun request(url: String, headers: Map<String, String> = emptyMap()) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = false
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = headers
    }

    private fun fails(r: android.webkit.WebResourceResponse) = runCatching { r.data.available() }.exceptionOrNull() is IOException
    private fun text(r: android.webkit.WebResourceResponse) = r.data.readBytes().decodeToString()

    @Test fun blockedRequestsStillFailOnOrdinarySites() {
        val url = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"
        assertTrue("as ad-block tests expect", fails(Stealth.response(request(url), url)))
        assertTrue(fails(Stealth.response(request(url), url, redirect = "none")))
        // A rule in the lists that names a stand-in is honoured everywhere.
        assertEquals(StandIns.ADSBYGOOGLE, text(Stealth.response(request(url), url, redirect = "googlesyndication_adsbygoogle.js")))
    }

    @Test fun onASiteThatChecksTheyLookAsIfTheyWorked() {
        fun quiet(url: String, vararg h: Pair<String, String>) = Stealth.response(request(url, mapOf(*h)), url, quiet = true)
        // The usual checks: AdSense's script by <script> or fetch, a bait "ads.js", a banner picture, a frame.
        val ads = quiet("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=ca-pub-1", "Accept" to "*/*", "Origin" to "https://news.example")
        assertEquals(200, ads.statusCode)
        assertEquals("application/javascript", ads.mimeType)
        assertEquals("https://news.example", ads.responseHeaders["Access-Control-Allow-Origin"])
        assertEquals(StandIns.ADSBYGOOGLE, text(ads))
        assertEquals(StandIns.BAIT_FLAGS, text(quiet("https://news.example/js/ads.js")))
        assertEquals(StandIns.BAIT_FLAGS, text(quiet("https://news.example/js/prebid-ads.js?v=2")))
        assertEquals(StandIns.NO_DETECTOR, text(quiet("https://cdn.example/fuckadblock.min.js")))
        assertEquals(StandIns.IMA, text(quiet("https://imasdk.googleapis.com/js/sdkloader/ima3.js")))
        assertEquals("image/gif", quiet("https://ads.example/banner_300x250.jpg").mimeType)
        assertEquals("text/html", quiet("https://ads.example/frame", "Accept" to "text/html,*/*").mimeType)
        assertEquals(StandIns.NOOP, text(quiet("https://ads.example/track", "Accept" to "*/*")))
        assertTrue("an ad video is still just blocked", fails(quiet("https://ads.example/spot.mp4")))
        // Ordinary scripts whose names only contain "ad" aren't taken for bait.
        assertEquals(StandIns.NOOP, text(quiet("https://ads.example/loader.js")))
    }

    @Test fun everyStandInTheListsNameExists() {
        val names = LISTS.flatMap { f -> Regex("[$,]redirect(?:-rule)?=([^,\\s:]+)").findAll(File("src/main/assets/filters/$f").readText()).map { it.groupValues[1] } }.toSet()
        assertTrue(names.size > 25)
        assertEquals("unknown stand-ins", emptyList<String>(), names.filter { it != "none" && Stealth.resource(it) == null })
        assertNull(Stealth.resource("none"))
        // The ones that need more than an empty script have it.
        listOf("google-ima.js", "amazon_apstag.js", "prebid-ads.js", "fuckadblock.js-3.2.0", "fingerprint2.js", "googletagservices_gpt.js").forEach {
            assertTrue(it, Stealth.resource(it)!!.body.size > StandIns.NOOP.length)
        }
    }

    @Test fun nearlyAllOfTheListsScriptletsRun() {
        val calls = LISTS.flatMap { f -> Regex("##\\+js\\((.+)\\)\\s*$", RegexOption.MULTILINE).findAll(File("src/main/assets/filters/$f").readText()).map { it.groupValues[1] } }
        // trusted-click-element presses buttons in cookie notices: not part of getting past walls.
        val known = calls.filterNot { it.startsWith("trusted-click-element") }
        val runs = known.count { Scriptlets.build(listOf(it)).isNotEmpty() }
        println("scriptlets supported: $runs of ${known.size}")
        assertTrue("$runs of ${known.size}", runs > known.size * 0.97)
        listOf("prevent-fetch, ads", "set-constant, a, 1", "remove-node-text.js, script, x", "abort-current-script, a").forEach { assertTrue(it, Scriptlets.build(listOf(it)).isNotEmpty()) }
        File("build/cookies-scriptlets-adwall.js").writeText(Scriptlets.build(listOf(
            "aost, document.getElementById, adsBlocked", "nofab", "alert-buster", "norafif, exoframe",
            "prevent-innerHTML, div, Werbeblocker", "spoof-css, .bait, display, block",
            "trusted-suppress-native-method, eval, '\"/chp_?ad/\"'", "prevent-fetch, adsbygoogle, length:10", "prevent-xhr, adsbygoogle, length:101",
            "trusted-replace-argument, document.getElementsByClassName, 0, json:\"ln-en\", condition, pagehead",
            "trusted-create-html, body, <div id=\"Googadsenseref\" onclick=\"boom()\"></div><script>window.ran=1</script>",
            "trusted-set-local-storage-item, seen, \$now\$", "trusted-override-element-method, HTMLElement.prototype.click, a[target]",
        )))
        File("build/cookies-standins.json").writeText(org.json.JSONObject().put("ima", StandIns.IMA).put("ads", StandIns.ADSBYGOOGLE)
            .put("gpt", StandIns.GPT).put("aps", StandIns.APSTAG).put("fp", StandIns.FINGERPRINT).put("nofab", StandIns.NO_DETECTOR).toString())
        assertNotNull(calls)
    }

    private companion object {
        val LISTS = listOf("ubo-filters.txt", "ubo-quick-fixes.txt", "ubo-privacy.txt", "ubo-badware.txt", "ubo-unbreak.txt", "ubo-annoyances-others.txt", "ubo-annoyances-cookies.txt")
    }
}
