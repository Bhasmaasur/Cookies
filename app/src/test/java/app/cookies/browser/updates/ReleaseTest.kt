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

    @Test fun stableReleasesOnly() {
        val data = release().toString()
        assertEquals("1.22.0", Release.parse(data, "1.21.0")?.version)
        assertNull(Release.parse(data, "1.22.0"))
        assertNull(Release.parse(data, "1.23.0"))
        for (key in listOf("draft", "prerelease")) {
            assertTrue(runCatching { Release.parse(release().put(key, true).toString(), "1.21.0") }.isFailure)
        }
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
