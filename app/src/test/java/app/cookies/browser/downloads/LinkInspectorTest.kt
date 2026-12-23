package app.cookies.browser.downloads

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkInspectorTest {
    private val base = "https://photos.example.com/post/42".toHttpUrl()

    @Test fun findsPhotosVideosAndFilesOnAPage() {
        val html = """
            <html><head><title>A day out</title>
            <meta property="og:image" content="https://cdn.example.com/full/beach.jpg?w=2048&amp;q=90">
            <meta property="og:video" content="/media/clip.mp4">
            <link rel="icon" href="/favicon.png">
            </head><body>
            <img src="/img/spacer.gif"><img src='/img/thumb.jpg' srcset="/img/a-480.jpg 480w, /img/a-1600.jpg 1600w">
            <img data-src="/lazy/cat.webp" src="data:image/gif;base64,R0lGOD">
            <a href="/docs/menu.pdf">Menu</a> <a href="/about">About</a>
            <a href="magnet:?xt=urn:btih:abc">m</a> <a href="https://files.example.com/linux.torrent">t</a>
            </body></html>
        """.trimIndent()
        val files = LinkInspector.scanHtml(html, base)
        val urls = files.map { it.url }
        assertEquals("the page's own video and share picture come first", "https://photos.example.com/media/clip.mp4", urls[0])
        assertEquals("https://cdn.example.com/full/beach.jpg?w=2048&q=90", urls[1])
        assertTrue(urls.contains("https://photos.example.com/media/clip.mp4"))
        assertTrue("largest srcset picture", urls.contains("https://photos.example.com/img/a-1600.jpg"))
        assertTrue("lazy images", urls.contains("https://photos.example.com/lazy/cat.webp"))
        assertTrue(urls.contains("https://photos.example.com/docs/menu.pdf"))
        assertTrue(urls.contains("https://files.example.com/linux.torrent"))
        assertFalse("no page links", urls.contains("https://photos.example.com/about"))
        assertFalse("no spacers or icons", urls.any { it.contains("spacer") || it.contains("favicon") })
        assertEquals(FileKind.TORRENT, files.first { it.url.endsWith(".torrent") }.kind)
        assertEquals(FileKind.DOCUMENT, files.first { it.url.endsWith(".pdf") }.kind)
        assertEquals("A day out", LinkInspector.titleOf(html))
    }

    @Test fun kindsFromNamesAndTypes() {
        assertEquals(FileKind.IMAGE, LinkInspector.kindOf("x", "image/jpeg"))
        assertEquals(FileKind.DOCUMENT, LinkInspector.kindOf("file.PDF"))
        assertEquals(FileKind.TORRENT, LinkInspector.kindOf("download", "application/x-bittorrent"))
        assertEquals(FileKind.APP, LinkInspector.kindOf("app.apk"))
        assertEquals(FileKind.OTHER, LinkInspector.kindOf("blob", "application/octet-stream"))
    }
}
