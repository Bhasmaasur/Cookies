package app.cookies.browser.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTest {
    private fun release() = JSONObject().put("tag_name", "v1.22.0")
        .put("draft", false).put("prerelease", false)
        .put("assets", JSONArray().put(JSONObject()
            .put("state", "uploaded").put("name", "Cookies-1.22.0.apk").put("size", 42)
            .put("browser_download_url", "https://github.com/Bhasmaasur/Cookies/releases/download/v1.22.0/Cookies-1.22.0.apk")
            .put("digest", "sha256:" + "a".repeat(64))))

    @Test fun policyChecks() { UpdatePolicyChecks.main(emptyArray()) }

    @Test fun enginePolicyChecks() { EnginePolicyChecks.main(emptyArray()) }

    @Test fun stableReleasesOnly() {
        val data = release().toString()
        assertEquals("1.22.0", Release.parse(data, "1.21.0")?.version)
        assertNull(Release.parse(data, "1.22.0"))
        assertNull(Release.parse(data, "1.23.0"))
        for (key in listOf("draft", "prerelease")) {
            assertTrue(runCatching { Release.parse(release().put(key, true).toString(), "1.21.0") }.isFailure)
        }
    }

    @Test fun restoredOffersMustStillBeNewerAndMatchThePublishedAsset() {
        val available = requireNotNull(Release.parse(release().toString(), "1.21.0"))
        val cache = available.cache()
        assertEquals(available, Release.restore(cache, "1.21.0"))
        assertNull(Release.restore(cache, "1.22.0"))
        assertNull(Release.restore(cache, "1.23.0"))
        assertNull(Release.restore(JSONObject(cache).put("url", "https://example.com/app.apk").toString(), "1.21.0"))
        assertNull(Release.restore(JSONObject(cache).put("size", 0).toString(), "1.21.0"))
        assertNull(Release.restore(JSONObject(cache).put("digest", "").toString(), "1.21.0"))
        assertNull(Release.restore("not JSON", "1.21.0"))
    }

    @Test fun onReturnAndDuringBrowsingCheckPromptly() {
        val now = 2_000_000_000_000L
        assertEquals(0L, UpdateTiming.untilCheck(0L, 0L, now))
        assertEquals(60_000L, UpdateTiming.untilCheck(now, now, now))
        assertEquals(1L, UpdateTiming.untilCheck(now, now, now + 59_999))
        assertEquals(0L, UpdateTiming.untilCheck(now, now, now + 60_000))
        assertEquals(0L, UpdateTiming.untilCheck(now, now, now + 15_000, now + 15_000))
        assertEquals(8_000L, UpdateTiming.untilCheck(now, now, now + 2_000, now + 2_000))
        assertEquals(0L, UpdateTiming.untilCheck(now + 1, now + 1, now))
    }

    @Test fun failuresAndLimitsApplyEvenOnResume() {
        val now = 2_000_000_000_000L
        assertEquals(40_000L, UpdateTiming.untilCheck(now - 1, now, now + 20_000, now + 20_000))
        assertEquals(0L, UpdateTiming.untilCheck(now - 1, now, now + 60_000))
        assertEquals(90_000L, UpdateTiming.untilCheck(0, now, now + 10_000, now + 10_000, now + 100_000))
    }

    @Test fun onlyRecogniseTheOfficialStableTagForFastChecks() {
        val url = "https://github.com/Bhasmaasur/Cookies/releases/tag/v1.27.0"
        assertEquals("1.27.0", UpdatePolicy.releaseHint(url))
        assertNull(UpdatePolicy.releaseHint(url + "-beta"))
        assertNull(UpdatePolicy.releaseHint(url.replace("Cookies", "AnotherApp")))
        assertNull(UpdatePolicy.releaseHint(null))
    }

    @Test fun laterOnlyDelaysTheSameVersionForOneDay() {
        val now = 2_000_000_000_000L
        val day = 86_400_000L
        assertEquals(day, UpdateTiming.untilReminder("1.26.0", "1.26.0", now, now))
        assertEquals(0L, UpdateTiming.untilReminder("1.26.1", "1.26.0", now, now))
        assertEquals(0L, UpdateTiming.untilReminder("1.26.0", "1.26.0", now, now + day))
        assertEquals(0L, UpdateTiming.untilReminder("1.26.0", "1.26.0", now + day, now))
    }

    @Test fun missingOrDuplicateAssetsFail() {
        val json = release()
        val assets = json.getJSONArray("assets")
        assets.put(assets.getJSONObject(0))
        assertTrue(runCatching { Release.parse(json.toString(), "1.21.0") }.isFailure)
        json.put("assets", JSONArray())
        assertTrue(runCatching { Release.parse(json.toString(), "1.21.0") }.isFailure)
    }
}
