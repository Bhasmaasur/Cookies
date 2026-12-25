package app.cookies.browser.downloads

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Advanced options in "Download from a link": what's typed there, checked, in the engine's words. */
class SiteOptionsTest {
    private fun args(o: SiteOptions, audio: Boolean = false) = o.args(audio)
    private fun List<Pair<String, String?>>.of(name: String) = firstOrNull { it.first == name }?.second
    private fun List<Pair<String, String?>>.has(name: String) = any { it.first == name }

    @Test fun nothingChosenAsksForNothingButTheDetails() {
        assertEquals(listOf("--embed-metadata" to null), args(SiteOptions()))
        assertEquals(emptyList<Any>(), args(SiteOptions(metadata = false)))
    }

    @Test fun trimTimesAreReadAndChecked() {
        assertEquals(90.0, SiteOptions.seconds("90")!!, 0.0)
        assertEquals(90.0, SiteOptions.seconds("1:30")!!, 0.0)
        assertEquals(3690.5, SiteOptions.seconds("1:01:30.5")!!, 0.0)
        for (bad in listOf("", "abc", "1:75", "-5", "1:2:3:4", "10-20", "*0-inf", "5 --exec x")) assertNull(bad, SiteOptions.seconds(bad))
        assertEquals("*90-120", args(SiteOptions(start = "1:30", end = "120")).of("--download-sections"))
        assertEquals("*0-12.500", args(SiteOptions(end = "12.5")).of("--download-sections"))
        assertEquals("*60-inf", args(SiteOptions(start = "60")).of("--download-sections"))
        assertTrue(args(SiteOptions(start = "60")).has("--force-keyframes-at-cuts"))
        assertNull(SiteOptions(start = "10", end = "20").problem())
        assertEquals("The trim end must be after its start", SiteOptions(start = "20", end = "10").problem())
        assertNotNull(SiteOptions(end = "soon").problem())
        // FFmpeg, which cuts, can't go through Tor.
        assertNotNull(SiteOptions(end = "20").problem(torOn = true))
        assertNull(SiteOptions().problem(torOn = true))
    }

    @Test fun subtitlesNeverAskForAHundredTranslations() {
        val auto = args(SiteOptions(subtitles = true, languages = "en, hi"))
        assertEquals("en,en-orig,en-US,en-GB,en-IN,hi,hi-orig", auto.of("--sub-langs"))
        assertTrue(auto.has("--write-auto-subs") && auto.has("--embed-subs"))
        val own = args(SiteOptions(subtitles = true, autoCaptions = false, embedSubtitles = false, languages = "hi"))
        assertEquals("hi.*,hi", own.of("--sub-langs"))
        assertFalse(own.has("--write-auto-subs") || own.has("--embed-subs"))
        assertFalse("sound has nowhere to show them", args(SiteOptions(subtitles = true), audio = true).has("--embed-subs"))
        assertNotNull(SiteOptions(subtitles = true, languages = "--exec, ;").problem())
        assertEquals("only codes get through", "hi,hi-orig", args(SiteOptions(subtitles = true, languages = "hi, .*, --exec, all1")).of("--sub-langs"))
    }

    @Test fun segmentsAndCovers() {
        assertEquals("sponsor,intro", args(SiteOptions(skip = linkedSetOf("sponsor", "intro", "made-up"))).of("--sponsorblock-remove"))
        assertFalse(args(SiteOptions(skip = setOf("made-up"))).has("--sponsorblock-remove"))
        assertTrue(args(SiteOptions(cover = true)).has("--embed-thumbnail"))
    }

    @Test fun headersCantBreakOutOrCarrySignIns() {
        val o = SiteOptions(referer = "https://a.example/watch?v=1", origin = "https://a.example/", headers = listOf("X-Token" to "abc", "" to ""))
        assertNull(o.problem())
        assertEquals(listOf("Referer:https://a.example/watch?v=1", "Origin:https://a.example", "X-Token:abc"), args(o).filter { it.first == "--add-header" }.map { it.second })
        for ((n, v) in listOf("Cookie" to "a=b", "Authorization" to "Bearer x", "Host" to "b.example", "X Y" to "1", "X" to "a\r\nCookie: b", "X" to "", "Range" to "bytes=0-")) {
            assertNotNull("$n: $v", SiteOptions.headerProblem(n, v))
            assertFalse(args(SiteOptions(headers = listOf(n to v))).has("--add-header"))
        }
        for (bad in listOf("javascript:alert(1)", "a.example", "https://a.example/\nX: y", "file:///etc")) {
            assertNotNull(bad, SiteOptions(referer = bad).problem())
            assertFalse(args(SiteOptions(referer = bad)).has("--add-header"))
        }
        assertFalse(args(SiteOptions(userAgent = "a\nb")).has("--user-agent"))
    }

    @Test fun theyLastAsLongAsTheDownload() {
        val o = SiteOptions(192, true, true, false, false, "hi", false, true, setOf("sponsor"), "5", "1:10", "https://a.example/", "https://a.example", "UA/1", listOf("X-A" to "b"))
        assertEquals(o, SiteOptions.fromJson(JSONObject(o.toJson().toString())))
        assertEquals(SiteOptions(), SiteOptions.fromJson(JSONObject()))
    }
}
