package app.cookies.browser.updates

import org.json.JSONObject

internal data class Release(val version: String, val url: String, val size: Long, val digest: String) {
    companion object {
        /** Null means a published version is already installed. Missing assets are errors. */
        fun parse(json: String, installed: String): Release? {
            val data = JSONObject(json)
            require(!data.getBoolean("draft") && !data.getBoolean("prerelease"))
            val tag = data.getString("tag_name")
            require(tag.startsWith("v"))
            val version = tag.drop(1)
            if (version == installed || UpdatePolicy.isNewer(installed, version)) return null
            require(UpdatePolicy.isNewer(version, installed))
            val assets = data.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .single { it.getString("name") == UpdatePolicy.fileName(version) }
            val url = apk.getString("browser_download_url")
            val size = apk.getLong("size")
            val digest = apk.getString("digest")
            require(apk.getString("state") == "uploaded")
            require(UpdatePolicy.acceptsAsset(version, apk.getString("name"), url, size, digest))
            return Release(version, url, size, digest)
        }
    }
}
