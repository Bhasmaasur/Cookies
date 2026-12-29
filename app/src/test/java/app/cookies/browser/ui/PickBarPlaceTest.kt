package app.cookies.browser.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bar of "Hide a part" stays off what you want to hide. */
class PickBarPlaceTest {
    private fun place(now: Int? = null, stuckTop: Int = 0, stuckBottom: Int = 2000, frame: IntRange? = null) = pickBarPlace(now, 150, 30, 0..2000, stuckTop, stuckBottom, frame)

    @Test fun atTheBottomWhereNothingIs() = assertEquals(1820, place())

    @Test fun aboveABannerAtTheBottom() = assertEquals(1520, place(stuckBottom = 1700))

    @Test fun awayFromWhatIsPicked() {
        assertEquals("up to the top", 30, place(frame = 1600..1990))
        assertEquals("below the page\u2019s own bar", 230, place(stuckTop = 200, frame = 1600..1990))
        assertEquals("nothing in the way: it stays", 900, place(now = 900, frame = 100..700))
        assertTrue("in the way", place(now = 900, frame = 800..1000) !in 621..1029)
    }

    @Test fun aPartAsLargeAsThePage() {
        // Nowhere is free: it's still on the screen, and off the banners.
        assertEquals(1520, place(stuckBottom = 1700, frame = 0..1700))
        assertEquals(1820, place(frame = -500..4000))
    }

    @Test fun aRoomTooSmall() = assertEquals(30, pickBarPlace(null, 150, 30, 0..160, 0, 160, null))
}
