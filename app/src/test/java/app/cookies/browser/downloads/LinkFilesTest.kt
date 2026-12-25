package app.cookies.browser.downloads

import app.cookies.browser.ui.isPlainFileLink
import app.cookies.browser.ui.linkPrompt
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LinkFilesTest {
    private val base = "https://example.org/page".toHttpUrl()
    private val client = OkHttpClient()

    @Test fun directFilesAndPageAddresses() {
        for (suffix in listOf("GIF", "jpeg", "webp", "avif", "svg", "heic", "pdf", "csv", "zip", "mp3", "mkv", "otf")) {
            assertTrue(suffix, isPlainFileLink("https://cdn.example.org/item.$suffix?x=1#more"))
        }
        assertFalse(isPlainFileLink("https://example.org/index.html?file=example.pdf"))
        assertFalse(isPlainFileLink("file:///example.gif"))
        assertEquals("a+b%.gif", LinkFormats.name("https://x.test/a+b%25.gif".toHttpUrl()))
        assertEquals("photo.gif", LinkFormats.withType("photo.jpg", "image/gif"))
        assertEquals("photo.jpeg", LinkFormats.withType("photo.jpeg", "image/jpeg"))
        assertEquals("data.custom", LinkFormats.withType("data.custom", "application/octet-stream"))
    }

    @Test fun scanFindsMixedFilesWithoutListingWebNavigation() {
        val files = LinkInspector.scanHtml("""
            <base href="/assets/">
            <video src="clip.mp4"></video>
            <picture><source srcset="lo.avif 1x, hi.avif 2x"></picture>
            <img data-original=loop.gif><img src="loop.gif#again">
            <img src="picture?format=webp&amp;id=3">
            <object data="manual" type="application/pdf"></object>
            <iframe src="guide.pdf#page=2"></iframe>
            <a href="xyz" download="table.csv">Save</a>
            <a download href="/get?id=7">One-off file</a>
            <a href="font.otf">Font</a><a href="a.zip">ZIP</a>
            <a href="about">About</a><a href="javascript:void(0)" download>Ignore</a>
        """.trimIndent(), base)
        assertEquals(listOf("clip.mp4","hi.avif","loop.gif","picture.webp","manual.pdf","guide.pdf",
            "table.csv","get","font.otf","a.zip"),files.map { it.name })
        assertEquals(2, files.count { LinkFilter.of(it) == LinkFilter.PDF })
        assertEquals(1, files.count { LinkFilter.of(it) == LinkFilter.GIFS })
        assertTrue(files.first { it.name == "table.csv" }.byLabel)
        assertTrue(files.any { it.url == "https://example.org/assets/picture?format=webp&id=3" })
    }

    @Test fun preserveDifferentQueriesAndLimitLargePages() {
        val files = LinkInspector.scanHtml((1..220).joinToString("") { "<img src='/full.gif?id=$it'>" }, base)
        assertEquals(160, files.size)
        assertEquals(160, files.map { it.url }.distinct().size)
    }

    @Test fun redirectedAttachmentAndUnknownFiles() = runBlocking {
        MockWebServer().use { site ->
            site.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/end"))
            site.enqueue(MockResponse().setHeader("Content-Disposition", "attachment; filename*=UTF-8''A%20book.pdf")
                .setBody("%PDF-1.7"))
            site.enqueue(MockResponse().setHeader("Content-Type", "application/vnd.example")
                .setHeader("Content-Disposition", "attachment; filename=report.special").setBody("sample"))
            val url = site.url("/start").toString()
            val inspector = LinkInspector(client)
            val pdf = (inspector.inspect(url, "Test") as LinkKind.File).file
            assertEquals(url, pdf.linkUrl)
            assertEquals("A book.pdf", pdf.name)
            assertEquals("application/pdf", pdf.mime)
            assertEquals(8L, pdf.bytes)
            val other = (inspector.inspect(site.url("/other").toString(), "Test") as LinkKind.File).file
            assertEquals(FileKind.OTHER, other.kind)
            assertEquals("report.special", other.name)
        }
    }

    @Test fun genericTypeAndLoginPageWithoutHeaders() = runBlocking {
        MockWebServer().use { site ->
            site.enqueue(MockResponse().setBody("GIF89a12345").setHeader("Content-Type", "application/octet-stream"))
            site.enqueue(MockResponse().setBody("<html><title>Log in</title></html>"))
            val inspector = LinkInspector(client)
            val gif = (inspector.inspect(site.url("/image").toString(), "Test") as LinkKind.File).file
            assertEquals("image.gif", gif.name)
            assertTrue((inspector.inspect(site.url("/login").toString(), "Test") as LinkKind.Page).isSignIn)
        }
    }

    @Test fun originalBytesSurviveFileDownload() {
        val dir = Files.createTempDirectory("link-files").toFile()
        try {
            MockWebServer().use { site ->
                // A two-frame, 1x1 looping GIF. Compare the entire response, including both frames.
                val animated = java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH/C05FVFNDQVBFMi4wAwEAAAAh+QQACgAAACwAAAAAAQABAAACAkQBACH5BAAKAAAALAAAAAABAAEAAAICTAEAOw==")
                val cases = listOf("image/gif" to animated, "image/png" to byteArrayOf(-119,80,78,71,13,10,26,10),
                    "application/pdf" to "%PDF-1.7\n%%EOF".toByteArray(), "application/zip" to byteArrayOf(80,75,3,4,0,0),
                    "application/octet-stream" to ByteArray(8192) { it.toByte() })
                for ((i, entry) in cases.withIndex()) {
                    val (mime, bytes) = entry
                    val url = site.url("/asset$i").toString()
                    repeat(2) { site.enqueue(MockResponse().setHeader("Content-Type", mime).setBody(Buffer().write(bytes))) }
                    val f = runBlocking { (LinkInspector(client).inspect(url, "Test") as LinkKind.File).file }
                    val job = DownloadJob(i.toLong(), url, emptyMap(), File(dir, "$i.part"), File(dir, "$i.d"), 4, false)
                    job.singleRequest = true
                    runBlocking { DownloadEngine(client).run(job) }
                    assertEquals(mime, f.mime)
                    assertArrayEquals(bytes, job.partFile.readBytes())
                }
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun directFileFallbackWhenRangesAreRejected() {
        val dir = Files.createTempDirectory("link-pdf").toFile()
        try {
            MockWebServer().use { site ->
                site.enqueue(MockResponse().setResponseCode(400))
                site.enqueue(MockResponse().setHeader("Content-Type", "application/pdf").setBody("%PDF-1.4"))
                val job = DownloadJob(1,site.url("/notes.pdf").toString(), emptyMap(), File(dir,"1.part"), File(dir,"1.d"),4,false)
                runBlocking { DownloadEngine(client).run(job) }
                assertEquals("%PDF-1.4",job.partFile.readText())
                assertEquals("bytes=0-0", site.takeRequest().getHeader("Range"))
                assertNull(site.takeRequest().getHeader("Range"))
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun realGifWinsOverMisleadingVideoHeadersAndName() {
        val dir = Files.createTempDirectory("gif-link").toFile()
        try {
            MockWebServer().use { site ->
                val bytes = java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH/C05FVFNDQVBFMi4wAwEAAAAh+QQACgAAACwAAAAAAQABAAACAkQBACH5BAAKAAAALAAAAAABAAEAAAICTAEAOw==")
                repeat(2) {
                    site.enqueue(MockResponse().setHeader("Content-Type", "video/mp4")
                        .setHeader("Content-Disposition", "inline; filename=loop.mp4").setBody(Buffer().write(bytes)))
                }
                val url = site.url("/loop").toString()
                val file = runBlocking { (LinkInspector(client).inspect(url, "Test") as LinkKind.File).file }
                assertEquals(LinkFilter.GIFS, LinkFilter.of(file))
                assertEquals("loop.gif", file.name)
                val job = DownloadJob(1L, url, emptyMap(), File(dir, "1.part"), File(dir, "1.d"), 4, false)
                job.singleRequest = linkPrompt(file).singleRequest
                runBlocking { DownloadEngine(client).run(job) }
                assertEquals("image/gif", job.mime)
                assertEquals("loop.gif", LinkFormats.withType(job.suggestedName!!, job.mime))
                assertArrayEquals(bytes, job.partFile.readBytes())
            }
        } finally { dir.deleteRecursively() }
    }

    @Test fun videoPreviewWithGifInStructuredDataAndLiveImages() {
        val files = LinkInspector.scanHtml("""
            <meta property="og:video" content="/player.mp4">
            <script type="application/ld+json">{"contentUrl":"https:\/\/cdn.example.org\/full.gif?x=1\u0026id=A%2BB"}</script>
            <video src="/player.mp4" data-gif="/loop.gif"></video>
            <img src="original.gif" srcset="cover.webp 2x">
            <div style="background-image:url(/anim.gif)"></div>
        """.trimIndent(), base)
        val page = LinkInspector.withLiveGifs(LinkKind.Page(base.toString(), "Demo", files), listOf(
            "https://example.org/loop.gif#again", "https://example.org/fromJS?format=gif",
            "https://name:password@example.org/skip.gif", "file:///ignore.gif", "https://example.org/blank.gif"))
        assertEquals(5, page.files.count { LinkFilter.of(it) == LinkFilter.GIFS })
        assertTrue(page.files.take(5).all { it.name.endsWith(".gif") })
        assertTrue(page.files.any { it.name == "player.mp4" && it.kind == FileKind.VIDEO })
        assertTrue(page.files.any { it.url == "https://cdn.example.org/full.gif?x=1&id=A%2BB" && !it.previewAllowed })
    }

    @Test fun opaqueAnimationLinksKeepTheirGifType() {
        val files = LinkInspector.scanHtml("""
            <meta property="og:image" content="/animation">
            <meta property="og:image:type" content="image/gif">
            <link rel="alternate" type="image/gif" href="/original">
        """.trimIndent(), base)
        assertEquals(listOf("animation.gif", "original.gif"), files.map { it.name })
        assertEquals("image/gif", LinkFormats.detectedType("GIF87a".toByteArray(), "video/mp4", "x"))
        assertEquals("x.apk", LinkFormats.withType("x.apk", "image/gif"))
    }

    @Test fun neverDisguiseRealVideosAsGifs() = runBlocking {
        MockWebServer().use { site ->
            site.enqueue(MockResponse().setHeader("Content-Type", "image/gif").setBody("0000ftypmp42"))
            val f = (LinkInspector(client).inspect(site.url("/loop.gif").toString(), "Test") as LinkKind.File).file
            assertEquals("video/mp4", f.mime)
            assertEquals("loop.mp4", f.name)
            assertEquals(FileKind.VIDEO, f.kind)
        }
    }

    @Test fun appsStillWarnAndPhotosUseOneRequest() {
        val page = "https://example.org/view?id=1"
        val photo = linkPrompt(PageFile("https://cdn.example.org/p.gif", "p.gif", FileKind.IMAGE), page)
        assertTrue(photo.singleRequest)
        assertEquals("https://example.org/", photo.referer)
        assertTrue(linkPrompt(PageFile("https://example.org/a.apk", "a.apk", FileKind.APP)).isApp)
        assertTrue(linkPrompt(PageFile("https://example.org/a.m3u8", "a.m3u8", FileKind.VIDEO)).isStream)
    }
}
