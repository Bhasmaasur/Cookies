package app.cookies.browser.ui

import androidx.compose.ui.graphics.Color
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.towards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageLightTest {
    @Test fun aPageInBetweenKeepsTheSideItHad() {
        assertTrue(PageLight.isLight(0.95f, null))
        assertFalse(PageLight.isLight(0.1f, null))
        assertTrue("still light", PageLight.isLight(0.5f, true))
        assertFalse("still dark", PageLight.isLight(0.5f, false))
        assertFalse(PageLight.isLight(0.3f, true))
        assertTrue(PageLight.isLight(0.7f, false))
    }

    @Test fun aSlowPhoneTakesFewerPictures() {
        assertEquals(80L, PageLight.pause(3f))
        assertEquals(160L, PageLight.pause(40f))
        assertEquals("one now and then, at the least", 1_000L, PageLight.pause(4_000f))
    }

    @Test fun aPictureInAFewFields() {
        val red = 0xFFFF0000.toInt(); val blue = 0xFF0000FF.toInt(); val white = 0xFFFFFFFF.toInt()
        // Four by four: red on the left, blue on the right, the last two lines white.
        val p = Pixels(IntArray(16) { if (it >= 8) white else if (it % 4 < 2) red else blue }, 4, 4)
        assertEquals(listOf(red, blue), p.shrunk(0, 2, 2, 1).argb.toList())
        assertEquals(listOf(white, white), p.shrunk(2, 4, 2, 1).argb.toList())
        assertEquals("more fields than there are lines", 4 * 10, p.shrunk(0, 4, 4, 10).argb.size)
        val calm = p.shrunk(0, 2, 2, 1).calmed(1f).argb.toList()
        assertEquals("one colour", calm[0], calm[1])
        assertEquals(0xFF800080.toInt(), calm[0])
        assertEquals("untouched", listOf(red, blue), p.shrunk(0, 2, 2, 1).calmed(0f).argb.toList())
        assertEquals(1f, p.shrunk(2, 4, 1, 1).brightness(), 0.01f)
        assertTrue(p.shrunk(0, 2, 1, 1).brightness() < 0.4f)
    }

    @Test fun aButtonAtTheEndOfAPageDoesNotTintTheBar() {
        val white = 0xFFFFFFFF.toInt(); val blue = 0xFF0071E3.toInt()
        val page = Pixels(IntArray(40) { if (it % 20 in 6..10) blue else white }, 20, 2)
        assertEquals(white, page.ground(0))
        // A photo has no colour of its own: the mean of it.
        val photo = Pixels(IntArray(20) { (255 shl 24) or (it * 12 shl 16) or (it * 12 shl 8) or it * 12 }, 20, 1)
        assertEquals(114, photo.ground(0) and 255)
    }

    @Test fun theBarsColoursFlowFromOneToTheNext() {
        val black = Pixels(IntArray(4) { 0xFF000000.toInt() }, 4, 1); val grey = Pixels(IntArray(4) { 0xFF808080.toInt() }, 4, 1)
        assertTrue("the first is there at once", grey.from(null, 0.5f) === grey)
        var now = black; var steps = 0
        while (now !== grey && steps < 20) { now = grey.from(now, 0.5f); steps++ }
        assertTrue("and it arrives, after a few steps: $steps", steps in 3..7)
    }

    @Test fun coloursMeetOnTheWay() {
        val light = browserColors(dark = false, night = false, accent = Color(0xFFC05308), backgroundTone = BackgroundTone.DEFAULT)
        val dark = browserColors(dark = true, night = false, accent = Color(0xFFC05308), backgroundTone = BackgroundTone.DEFAULT)
        assertEquals(light, light.towards(dark, 0f))
        assertEquals(dark, light.towards(dark, 1f))
        assertFalse(light.towards(dark, 0.4f).isDark)
        assertTrue(light.towards(dark, 0.6f).isDark)
    }
}
