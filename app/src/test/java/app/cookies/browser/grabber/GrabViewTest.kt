package app.cookies.browser.grabber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrabViewTest {
    private val tall = GrabFacts(GrabKind.IMAGE, setOf("JPG"), 500, 750, PictureHue.RED, "a.example")
    private val wide = GrabFacts(GrabKind.IMAGE, setOf("PNG", "WEBP"), 3840, 2160, PictureHue.BLUE, "b.example", versions = 3)
    private val film = GrabFacts(GrabKind.VIDEO, setOf("MP4"), 1920, 1080, site = "a.example")
    private val book = GrabFacts(GrabKind.FILE, setOf("PDF"), site = "a.example")
    private val icon = GrabFacts(GrabKind.IMAGE, setOf("PNG"), 32, 32, small = true)
    private val all = listOf(tall, wide, film, book, icon)
    private fun left(v: GrabView) = all.filter(v::accepts)

    @Test fun eachFilterDoesWhatItSays() {
        assertEquals(listOf(tall, wide, film, book), left(GrabView()))
        assertEquals(all, left(GrabView(hideSmall = false)))
        assertEquals(listOf(tall), left(GrabView(shape = GrabShape.TALL)))
        assertEquals(listOf(wide, film), left(GrabView(shape = GrabShape.WIDE)))
        assertEquals("by the short side, as with videos", listOf(wide, film), left(GrabView(lines = 1080)))
        assertEquals(listOf(wide), left(GrabView(lines = 2160)))
        assertEquals(listOf(tall), left(GrabView(hues = setOf(PictureHue.RED, PictureHue.PINK))))
        assertEquals(listOf(wide, book), left(GrabView(formats = setOf("WEBP", "PDF"))))
        assertEquals(listOf(tall, film, book), left(GrabView(sites = setOf("a.example"))))
        assertEquals(listOf(wide), left(GrabView(severalOnly = true)))
        assertEquals(listOf(film), left(GrabView(sites = setOf("a.example"), lines = 720)))
    }

    @Test fun whatIsntKnownIsntHidden() {
        val original = GrabFacts(GrabKind.IMAGE, setOf("JPG"), 500, 750, unmeasured = true)
        assertTrue(GrabView(lines = 2160).accepts(original))
        assertTrue("selected things stay in sight", GrabView().accepts(GrabFacts(GrabKind.IMAGE, emptySet(), 20, 20, small = true, selected = true)))
        assertFalse(GrabView(selectedOnly = true).accepts(tall))
    }

    @Test fun theNumberOnTheButtonCountsWhatYouTurnedOn() {
        assertEquals(0, GrabView().active)
        assertEquals(3, GrabView(lines = 720, shape = GrabShape.TALL, hues = setOf(PictureHue.RED, PictureHue.BLUE)).active)
        assertEquals(1, GrabView(hideSmall = false).active)
    }

    // ---- what "Select best" picks

    @Test fun theBestAreAFew() {
        assertEquals(listOf(0, 1, 1, 1, 3, 5, 10, 10), listOf(0, 1, 2, 5, 12, 30, 53, 212).map(GrabBest::share))
        assertEquals(15, GrabBest.step(10, 53, more = true)); assertEquals(53, GrabBest.step(50, 53, more = true)); assertEquals(53, GrabBest.step(53, 53, more = true))
        assertEquals(5, GrabBest.step(10, 53, more = false)); assertEquals(1, GrabBest.step(1, 53, more = false))
        assertEquals("one of each kind before a second of any", listOf("film", "a", "b", "clip", "c"), GrabBest.interleave(listOf(listOf("film", "clip"), listOf("a", "b", "c"))))
    }

    @Test fun bigPicturesBeatSmallOnesAndBannersComeLast() {
        fun s(w: Int, h: Int, original: Boolean = false, furniture: Boolean = false, small: Boolean = false) = GrabBest.score(GrabBest.Picture(w, h, original, null, furniture, small))
        assertTrue(s(3000, 2000) > s(1200, 800))
        assertTrue(s(500, 750, original = true) > s(500, 750))
        assertTrue("the page's own banner", s(1200, 630, furniture = true) < s(500, 750))
        assertTrue("a strip", s(2000, 300) < s(700, 500))
        assertTrue(s(64, 64, small = true) < s(200, 200))
    }
}
