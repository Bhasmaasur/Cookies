package app.cookies.browser

import app.cookies.browser.reader.Article
import app.cookies.browser.reader.ReadAloud
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Translating, the reading view's article, and what a picked thing may be called. */
class PageToolsTest {
    @Test fun aTranslatedPageHasAnAddressOfItsOwnAndBack() {
        val pages = mapOf(
            "https://en.wikipedia.org/wiki/Cookie" to "https://en-wikipedia-org.translate.goog/wiki/Cookie?_x_tr_sl=auto&_x_tr_tl=hi&_x_tr_hl=hi",
            "https://my-site.example/a?b=1&c=2#d" to "https://my--site-example.translate.goog/a?b=1&c=2&_x_tr_sl=auto&_x_tr_tl=hi&_x_tr_hl=hi#d",
            "http://plain.example" to "https://plain-example.translate.goog/?_x_tr_sl=auto&_x_tr_tl=hi&_x_tr_hl=hi&_x_tr_sch=http",
        )
        for ((page, there) in pages) {
            assertEquals(there, Translate.address(page, "hi"))
            assertEquals(if (page == "http://plain.example") "$page/" else page, Translate.original(there))
        }
        for (none in listOf("https://192.168.1.1/", "https://router/", "https://a.example:8443/x", "https://user@a.example/", "about:blank", "https://en-wikipedia-org.translate.goog/"))
            assertNull(none, Translate.address(none, "hi"))
        assertNull(Translate.original("https://en.wikipedia.org/wiki/Cookie"))
    }

    @Test fun theLanguageItBeginsWithIsThePhones() {
        fun first(vararg tags: String) = Translate.preferred(tags.map { Locale.forLanguageTag(it) })
        assertEquals("hi", first("hi-IN", "en-IN"))
        assertEquals("en", first("en-IN", "hi-IN"))
        assertEquals("zh-TW", first("zh-HK"))
        assertEquals("zh-CN", first("zh-CN"))
        assertEquals("en", first("xx"))
        assertEquals("Deutsch" to "German", Translate.names("de", Locale.ENGLISH))
        assertTrue(Translate.LANGUAGES.all { Translate.names(it, Locale.ENGLISH).second.length > 2 })
    }

    private fun article(pieces: String, title: String = "A title", by: String = "") =
        Article.parse("""{"title":"$title","by":"$by","site":"Paper","lang":"en-GB","dir":"","b":[$pieces]}""", "https://paper.example/x")

    @Test fun anArticleInPieces() {
        val a = article(
            """{"t":"h2","s":[["A title",0]]},{"t":"p","s":[["By Ann Writer",0]]},{"t":"p","s":[["Some ",0],["bold",1]]},""" +
                """{"t":"p","s":[["See ",0],["this",0,"https://paper.example/y"],["[1]",8]]},{"t":"li","d":2,"n":3,"s":[["Third",0]]},{"t":"img","u":"https://paper.example/p.jpg","a":"A hill","w":1200,"h":800},""" +
                """{"t":"pre","s":[["x = 1",0]]},{"t":"tab","r":[["A","B"],["1","2"]]},{"t":"new","s":[["?",0]]},{"t":"hr"}""", by = "Ann Writer",
        )!!
        assertEquals("the headline and the name aren't said twice", "Some bold", (a.pieces[0] as Article.Text).plain)
        val link = a.pieces[1] as Article.Text
        assertEquals("https://paper.example/y", link.runs[1].link)
        assertEquals("a footnote's number isn't read out", "See this", link.spoken)
        assertEquals(2 to 3, (a.pieces[2] as Article.Text).let { it.depth to it.number })
        assertEquals(1.5f, (a.pieces[3] as Article.Picture).ratio!!, 0.01f)
        assertEquals("", a.pieces[4].spoken)
        assertEquals(listOf("A", "B"), (a.pieces[5] as Article.Table).rows[0])
        assertEquals("what it doesn't know, and a line at the end, are left out", 6, a.pieces.size)
        assertEquals(1, a.minutes)
        assertNull(article(""))
        assertNull(Article.parse("nonsense", "https://x.example/"))
        assertNull(article("""{"t":"p","s":[["x",0]]}""", title = ""))
        assertNotNull(article("""{"t":"p","s":[["x",0]]}"""))
    }

    @Test fun wordsAreCountedInAnyScript() {
        assertEquals(4, Article.countWords("It\u2019s a well-known thing"))
        assertEquals(3, Article.countWords("\u092f\u0939 \u090f\u0915 \u0935\u093e\u0915\u094d\u092f"))
        assertEquals(3, Article.countWords("\u4eca\u5929\u5929\u6c14\u5f88\u597d"))
    }

    @Test fun aLongParagraphIsReadInPieces() {
        assertEquals(listOf("Short."), ReadAloud.pieces("Short."))
        val long = "This is a sentence of some length. ".repeat(100).trim()
        val parts = ReadAloud.pieces(long, 400)
        assertTrue(parts.all { it.length <= 400 && it.endsWith(".") })
        assertEquals("nothing is lost", long, parts.joinToString(" "))
        val words = "word ".repeat(500).trim()
        assertEquals(words, ReadAloud.pieces(words, 300).joinToString(" "))
        assertEquals("no place to cut", 1000, ReadAloud.pieces("x".repeat(1000), 300).sumOf { it.length })
        assertEquals(emptyList<String>(), ReadAloud.pieces("  \n "))
    }

    @Test fun aPickedNameStaysOneRule() {
        for (good in listOf("#promo", "div.ad-card:nth-of-type(2)", "main > section[aria-label=\"Ads\"]")) assertTrue(good, PageTools.isSelector(good))
        for (bad in listOf("", "x", "a\nb##c", "a{}", "a##b", "x".repeat(600))) assertFalse(bad, PageTools.isSelector(bad))
    }
}
