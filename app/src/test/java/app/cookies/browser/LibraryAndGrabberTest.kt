package app.cookies.browser

import app.cookies.browser.data.Backup
import app.cookies.browser.data.Bookmark
import app.cookies.browser.data.BookmarkCodec
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.GrabScript
import app.cookies.browser.grabber.Grabber
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class LibraryAndGrabberTest {

    @Test fun classifiesWhatThePageOffers() {
        assertEquals(GrabKind.IMAGE, Grabber.classify("https://cdn.x.com/a/photo.JPG?w=800"))
        assertEquals(GrabKind.IMAGE, Grabber.classify("https://cdn.x.com/img/abc123", "image"))
        assertEquals(GrabKind.VIDEO, Grabber.classify("https://cdn.x.com/v/clip.mp4"))
        assertEquals(GrabKind.STREAM, Grabber.classify("https://cdn.x.com/hls/master.m3u8"))
        assertEquals(GrabKind.AUDIO, Grabber.classify("https://cdn.x.com/ep.mp3"))
        assertEquals(GrabKind.FILE, Grabber.classify("https://x.com/files/report.pdf"))
        assertEquals(GrabKind.FILE, Grabber.classify("https://x.com/app-release.apk"))
        assertNull(Grabber.classify("https://x.com/about", "link"))
        assertNull(Grabber.classify("data:image/png;base64,AAAA", "image"))
    }

    @Test fun parsesScanAndMergesSniffedItems() {
        val json = """[
          {"u":"https://x.com/a.jpg","k":"image","w":1200,"h":800,"l":"Sunset"},
          {"u":"https://x.com/a.jpg#frag","k":"image","w":0,"h":0,"l":""},
          {"u":"https://x.com/icon.png","k":"image","w":24,"h":24,"l":""},
          {"u":"https://x.com/doc.pdf","k":"link","l":"Annual report"},
          {"u":"https://x.com/page","k":"link","l":"Next"},
          {"u":"https://x.com/v.mp4","k":"video","l":"Clip"}
        ]"""
        val scanned = Grabber.parseScan(json)
        assertEquals(5, scanned.size) // the plain page link is dropped
        val merged = Grabber.merge(
            scanned,
            listOf(MediaCandidate("https://x.com/v.mp4", MediaKind.VIDEO, "Clip", "https://x.com"),
                MediaCandidate("https://x.com/live/master.m3u8", MediaKind.STREAM, "Live", "https://x.com")),
            listOf("https://x.com/a.jpg", "https://cdn.x.com/lazy/9f8e7d"),
        )
        assertEquals(listOf(GrabKind.VIDEO, GrabKind.STREAM, GrabKind.IMAGE, GrabKind.IMAGE, GrabKind.IMAGE, GrabKind.FILE), merged.map { it.kind })
        assertEquals(1200, merged.first { it.url.endsWith("a.jpg") }.width) // page data wins over the sniffer
        assertTrue(merged.any { it.url.endsWith("9f8e7d") && it.fromNetwork })
    }

    @Test fun keepsVideoPostersAndPagePreview() {
        val json = """[
          {"u":"https://x.com/og.jpg","k":"meta-image","l":"Preview image"},
          {"u":"https://x.com/v.mp4","k":"video","l":"Clip","p":"https://x.com/poster.jpg"},
          {"u":"https://x.com/a.mp3","k":"audio","l":"Song","p":"javascript:alert(1)"}
        ]"""
        val scanned = Grabber.parseScan(json)
        assertEquals("https://x.com/poster.jpg", scanned.first { it.kind == GrabKind.VIDEO }.poster)
        assertEquals("", scanned.first { it.kind == GrabKind.AUDIO }.poster) // only web addresses
        assertTrue(scanned.first { it.url.endsWith("og.jpg") }.isPagePreview)
        assertEquals("https://x.com/poster.jpg", Grabber.pagePreview(scanned))
        assertEquals("https://x.com/og.jpg", Grabber.pagePreview(scanned.filter { it.kind != GrabKind.VIDEO }))
        assertNull(Grabber.pagePreview(emptyList()))
    }

    @Test fun parsesQuotes() {
        val json = """[
          {"q":"  Be   kind. ","a":"Someone","h":"<blockquote>…</blockquote>"},
          {"q":"Too many requests. Obtain an auth key for unlimited access.","a":"zenquotes.io"},
          {"q":"","a":"Empty"},
          {"q":"${"x".repeat(300)}","a":"Long"}
        ]"""
        val quotes = app.cookies.browser.data.QuoteStore.parse(json)
        assertEquals(listOf(app.cookies.browser.data.Quote("Be kind.", "Someone")), quotes)
        assertTrue(app.cookies.browser.data.QuoteStore.parse("not json").isEmpty())
        assertTrue(app.cookies.browser.data.QuoteStore.builtIn.size >= 20)
    }

    @Test fun smallImagesAreRecognised() {
        assertTrue(Grabber.isSmall(GrabItem("https://x.com/i.png", GrabKind.IMAGE, 24, 24), null))
        assertTrue(Grabber.isSmall(GrabItem("https://x.com/p.gif", GrabKind.IMAGE), 43))
        assertFalse(Grabber.isSmall(GrabItem("https://x.com/p.jpg", GrabKind.IMAGE, 1200, 800), 250_000))
        assertFalse(Grabber.isSmall(GrabItem("https://x.com/v.mp4", GrabKind.VIDEO), 100))
    }

    @Test fun fileNames() {
        assertEquals("Annual Report 2026.pdf", Grabber.fileName(GrabItem("https://x.com/f/Annual%20Report%202026.pdf", GrabKind.FILE), "Page", 0))
        assertEquals("photo.webp", Grabber.fileName(GrabItem("https://x.com/i/photo.webp?w=2", GrabKind.IMAGE), "Page", 3))
        assertEquals("Sunset 2", Grabber.fileName(GrabItem("https://cdn.x.com/img/abc123", GrabKind.IMAGE, label = "Sunset"), "Page", 2))
        assertEquals("Coast walk.mp4", Grabber.fileName(GrabItem("https://x.com/hls/master.m3u8", GrabKind.STREAM, label = "Coast walk"), "Page", 0))
    }

    @Test fun bookmarksHtmlRoundTripAndChromeImport() {
        val list = listOf(Bookmark(1, "https://example.com/a?x=1&y=2", "Tom & Jerry <fan site>", 1_700_000_000_000))
        val html = BookmarkCodec.toHtml(list)
        val back = BookmarkCodec.fromHtml(html)
        assertEquals(1, back.size)
        assertEquals("https://example.com/a?x=1&y=2", back[0].url)
        assertEquals("Tom & Jerry <fan site>", back[0].title)
        assertEquals(1_700_000_000_000, back[0].createdAt)

        val chrome = """<!DOCTYPE NETSCAPE-Bookmark-file-1>
<DL><p>
    <DT><H3 ADD_DATE="1" PERSONAL_TOOLBAR_FOLDER="true">Bookmarks bar</H3>
    <DL><p>
        <DT><A HREF="https://news.ycombinator.com/" ADD_DATE="1690000000" ICON="data:image/png;base64,iVBOR">Hacker News</A>
        <DT><A HREF="javascript:alert(1)">Bookmarklet</A>
        <DT><A HREF="https://www.wikipedia.org/" ADD_DATE="1690000001">Wikipedia</A>
    </DL><p>
</DL><p>"""
        val imported = BookmarkCodec.fromHtml(chrome)
        assertEquals(listOf("Hacker News", "Wikipedia"), imported.map { it.title }) // the javascript: bookmarklet is refused
    }

    @Test fun backupRejectsOtherFilesAndNewerVersions() {
        try { Backup.parse("{\"hello\":1}"); fail() } catch (e: IllegalArgumentException) {}
        try { Backup.parse("not json"); fail() } catch (e: IllegalArgumentException) {}
        try { Backup.parse("{\"format\":\"${Backup.FORMAT}\",\"version\":99}"); fail() } catch (e: IllegalArgumentException) {}
        // Backups saved before the app was renamed still import.
        val p = Backup.parse("""{"format":"${Backup.FORMAT}","version":1,"exportedAt":5,
            "settings":{"accent":"sage","connections":12},"shieldsOff":["example.com"],
            "bookmarks":[{"url":"https://a.com","title":"A"},{"url":"file:///etc/passwd","title":"bad"}],
            "history":[{"u":"https://b.com","t":"B","v":3,"l":9}]}""")
        assertEquals(1, p.bookmarks.size)
        assertEquals(1, p.history.size)
        assertEquals("sage", p.settings!!.getString("accent"))
        assertTrue(p.summary.contains("1 bookmarks"))
    }

    @Test fun writesGrabScriptForBrowserCheck() {
        File("build/cookies-grab-script.js").writeText(GrabScript.SCAN)
    }
}
