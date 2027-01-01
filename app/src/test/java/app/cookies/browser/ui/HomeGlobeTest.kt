package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import app.cookies.browser.data.ColourCode
import app.cookies.browser.data.Quote
import app.cookies.browser.ui.theme.CookiesTheme
import app.cookies.browser.ui.theme.accentOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import kotlin.math.abs

/** The home page with its Earth: a finger turns it, the page still scrolls beside it, and it follows the clock. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi", application = android.app.Application::class)
class HomeGlobeTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    private val turn = Turn(Place(20f, 82.5f))
    private var time = Instant.parse(EVENING).toEpochMilli()

    private fun show(
        icon: CookieIcon = CookieIcon.Sky, dark: Boolean = false, night: Boolean = false, reduce: Boolean = false, photo: Bitmap? = null,
        quote: Quote? = null, stats: Boolean = false, intro: Boolean = false,
    ) {
        rule.setContent {
            CookiesTheme(dark, night, accentOf(ColourCode.DEFAULT_ACCENT, icon.look, dark), serifHeadings = false, reduceMotion = reduce, look = icon.look) {
                androidx.compose.runtime.CompositionLocalProvider(LocalCookieIcon provides icon) {
                    HomeContent("Evening", quote, photo?.asImageBitmap(), 1284, 96, 12, showStats = stats, intro = intro, barAtTop = true, barAtBottom = true, turn = turn, now = { time })
                }
            }
        }
        rule.waitForIdle()
    }

    private val earth get() = rule.onNodeWithContentDescription("Earth, with day and night as they are now")
    private val word get() = rule.onNodeWithText("Evening").fetchSemanticsNode().boundsInRoot
    private fun picture(): Bitmap { lateinit var b: Bitmap; rule.runOnUiThread { b = rule.activity.picture() }; return b }
    private fun save(name: String) {
        java.io.File("build/pictures").mkdirs()
        java.io.FileOutputStream("build/pictures/$name.png").use { picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun aFingerTurnsItAnyWay() {
        show()
        val before = word
        earth.performTouchInput { down(center); repeat(12) { moveBy(Offset(-width / 48f, 0f)) } }
        assertTrue("the east comes into view: ${turn.lon}", turn.lon > 95f)
        earth.performTouchInput { repeat(12) { moveBy(Offset(0f, height / 48f)) } }
        assertTrue("and the north: ${turn.lat}", turn.lat > 35f)
        assertEquals("the page stays where it is", before, word)
        // Held still and let go, it stays.
        earth.performTouchInput { advanceEventTime(400); up() }
        rule.waitForIdle()
        val at = turn.lon
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(at, turn.lon, 0.5f)
    }

    @Test fun letGoInFlightItTurnsOnAndComesToRest() {
        show()
        rule.mainClock.autoAdvance = false
        earth.performTouchInput { down(center); repeat(8) { moveBy(Offset(width / 30f, 0f), 12) }; up() }
        val at = turn.lon
        rule.mainClock.advanceTimeBy(200)
        val soon = turn.lon
        assertTrue("$at, $soon", soon < at - 5f)
        rule.mainClock.advanceTimeBy(6_000)
        val rest = turn.lon
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("at rest", rest, turn.lon, 0f)
        // Caught with a finger, it stops at once.
        earth.performTouchInput { down(center); repeat(8) { moveBy(Offset(width / 30f, 0f), 12) }; up() }
        rule.mainClock.advanceTimeBy(100)
        earth.performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(50)
        val caught = turn.lon
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("caught", caught, turn.lon, 0f)
        earth.performTouchInput { up() }
    }

    @Test fun withLessMotionItStaysWhereItIsLetGo() {
        show(reduce = true)
        rule.mainClock.autoAdvance = false
        earth.performTouchInput { down(center); repeat(8) { moveBy(Offset(width / 30f, 0f), 12) }; up() }
        val at = turn.lon
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(at, turn.lon, 0f)
        assertTrue(at < 80f)
    }

    @Test fun besideItThePageMovesAsEver() {
        show()
        val before = word
        // In the corner of its square, and so beside the round Earth.
        earth.performTouchInput { down(Offset(4f, 4f)); repeat(12) { moveBy(Offset(0f, 20f)) } }
        assertEquals("the Earth stays", 82.5f, turn.lon, 0f)
        assertEquals(20f, turn.lat, 0f)
        assertTrue("the page stretches: $before, $word", word.top > before.top + 1f)
        earth.performTouchInput { advanceEventTime(200); up() }
        rule.waitForIdle()
        assertEquals(before, word)
    }

    /** The share of the Earth's middle that's light. */
    private fun lightness(): Double {
        val at = earth.fetchSemanticsNode().boundsInWindow
        val b = picture()
        var sum = 0.0; var n = 0
        for (x in (at.left + at.width * 0.2f).toInt()..(at.right - at.width * 0.2f).toInt() step 3) for (y in (at.top + at.height * 0.2f).toInt()..(at.bottom - at.height * 0.2f).toInt() step 3) {
            val p = b.getPixel(x, y); sum += (android.graphics.Color.red(p) + android.graphics.Color.green(p) + android.graphics.Color.blue(p)) / 765.0; n++
        }
        return sum / n
    }

    @Test fun itFollowsTheClock() {
        show()
        time = Instant.parse(NOON).toEpochMilli()
        rule.mainClock.advanceTimeBy(61_000); rule.waitForIdle()
        val noon = lightness()
        time = Instant.parse(NIGHT).toEpochMilli()
        rule.mainClock.advanceTimeBy(61_000); rule.waitForIdle()
        val night = lightness()
        assertTrue("noon $noon, night $night", noon > night * 1.8)
    }

    /** What moved on the home page for as long as it was open kept the phone busy and warm. */
    @Test fun untouchedItRests() {
        show(intro = true)
        rule.mainClock.advanceTimeBy(20_000)
        rule.waitForIdle()
        assertEquals(0, runBlocking { Recomposer.runningRecomposers.value.count { it.state.first() == Recomposer.State.PendingWork } })
        val still = picture()
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(still.sameAs(picture()))
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-420dpi") fun itFitsAPhoneOnItsSide() {
        show(stats = true)
        val at = earth.fetchSemanticsNode().boundsInRoot
        assertTrue("$at", at.width == at.height && at.height < rule.activity.window.decorView.height / 2)
        save("earth-on-its-side")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-320dpi") fun itLeavesRoomOnASmallPhone() {
        show(stats = true)
        val at = earth.fetchSemanticsNode().boundsInRoot
        assertTrue("$at, $word", at.bottom < word.top && word.bottom < rule.activity.window.decorView.height)
        assertFalse("as large as the cookie was, or nearly", at.width < 104 * 2f - 1)
        save("earth-small-phone")
    }

    // Pictures, to look at.
    private val lesson = Quote("Small steps every day take you further than one great leap.", "Short lesson", lesson = true)
    @Test fun pictureSkyByDay() { time = at(NOON); show(quote = lesson, stats = true); save("earth-sky-light-noon") }
    @Test fun pictureSkyEvening() { show(); save("earth-sky-light-evening") }
    @Test fun pictureSkyNight() { time = at(NIGHT); show(); save("earth-sky-light-night") }
    @Test fun pictureSkyDark() { show(dark = true); save("earth-sky-dark-evening") }
    @Test fun pictureSkyBlack() { time = at(NIGHT); show(dark = true, night = true); save("earth-sky-black-night") }
    @Test fun pictureGolden() { show(CookieIcon.Classic); save("earth-golden-light-evening") }
    @Test fun pictureLemon() { time = at(NOON); show(CookieIcon.Lemon); save("earth-lemon-light-noon") }
    @Test fun pictureStrawberry() { show(CookieIcon.Strawberry); save("earth-strawberry-light-evening") }
    @Test fun pictureForest() { show(CookieIcon.Forest, dark = true); save("earth-forest-dark-evening") }
    @Test fun picturePaper() { show(CookieIcon.Paper); save("earth-paper-light-evening") }
    @Test fun pictureOriginal() { show(CookieIcon.Original, dark = true, night = true); save("earth-original-black-evening") }
    @Test fun picturePhoto() {
        val photo = Bitmap.createBitmap(411, 891, Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 411f, 891f, intArrayOf(0xFF3B6E4A.toInt(), 0xFFD9B46A.toInt(), 0xFF6A3A2A.toInt()), null, android.graphics.Shader.TileMode.CLAMP) }
        android.graphics.Canvas(photo).drawPaint(paint)
        show(photo = photo); save("earth-over-a-photo")
    }
    @Test fun pictureOpening() {
        rule.mainClock.autoAdvance = false
        show(intro = true)
        rule.mainClock.advanceTimeBy(300); save("earth-opening-300ms")
        rule.mainClock.advanceTimeBy(3_000)
        assertTrue(abs(turn.lon - 82.5f) < 0.01f)
        save("earth-opening-done")
    }
    private fun at(time: String) = Instant.parse(time).toEpochMilli()

    private companion object {
        /** In India: the sun going down, midday, and half past one at night. */
        const val EVENING = "2027-01-02T12:00:00Z"
        const val NOON = "2027-01-02T06:30:00Z"
        const val NIGHT = "2027-01-01T20:00:00Z"
    }
}
