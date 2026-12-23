package app.cookies.browser.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.cookies.browser.ui.theme.Accent
import app.cookies.browser.ui.theme.CookiesTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lists, pages, rows and empty screens stretch when pulled past their ends, and spring back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-mdpi")
class ElasticTest {
    @get:Rule val rule = createComposeRule()

    private fun show(reduce: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { CookiesTheme(dark = false, accent = Accent.entries.first(), serifHeadings = true, reduceMotion = reduce) { content() } }
        rule.waitForIdle()
    }

    private fun bounds(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Puts a finger down on "area" and moves it by [y] (and [x]), without letting go. */
    private fun pull(y: Float = 0f, x: Float = 0f) = rule.onNodeWithTag("area").performTouchInput {
        down(center); repeat(10) { moveBy(Offset(x / 10, y / 10)) }
    }
    private fun letGo() { rule.onNodeWithTag("area").performTouchInput { advanceEventTime(200); up() }; rule.waitForIdle() }

    @Test fun aLongPageStretchesAtBothEnds() {
        show { Column(Modifier.fillMaxSize().testTag("area").elastic().verticalScroll(rememberScrollState())) {
            repeat(30) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) }
        } }
        val before = bounds("row10")
        pull(y = 300f)
        assertEquals("held at the top", 0f, bounds("row0").top, 0.5f)
        val near = bounds("row2").top - 100f
        val far = bounds("row10").top - before.top
        assertTrue("further from the edge moves more: $near, $far", near > 3f && far > near * 3)
        assertTrue("rows grow with it", bounds("row10").height > 51f)
        letGo()
        assertEquals("springs back", before, bounds("row10"))

        // The other end.
        repeat(4) { rule.onNodeWithTag("area").performTouchInput { swipeUp(durationMillis = 80) }; rule.waitForIdle() }
        assertEquals(800f, bounds("row29").bottom, 0.5f)
        pull(y = -300f)
        assertEquals("held at the bottom", 800f, bounds("row29").bottom, 0.5f)
        assertTrue("pulled up", bounds("row20").top < 800f - 10 * 50f - 5f)
        letGo()
        assertEquals(300f, bounds("row20").top, 0.5f)
    }

    @Test fun goingBackGivesTheStretchBackBeforeScrolling() {
        show { Column(Modifier.fillMaxSize().testTag("area").elastic().verticalScroll(rememberScrollState())) {
            repeat(30) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) }
        } }
        pull(y = 200f)
        val slop = 200f - 30f // roughly what was left of it after Android's touch slop
        rule.onNodeWithTag("area").performTouchInput { moveBy(Offset(0f, -100f)) }
        rule.waitForIdle()
        assertTrue("less stretched, still held at the top", bounds("row0").top == 0f && bounds("row0").height > 50.05f)
        rule.onNodeWithTag("area").performTouchInput { moveBy(Offset(0f, -slop)) }
        rule.waitForIdle()
        assertTrue("then it scrolls: ${bounds("row1")}", bounds("row1").top < 50f && bounds("row5").height in 49.9f..50.1f)
        letGo()
    }

    @Test fun shortPagesAndEmptyScreensStretchToo() {
        // Android's own does nothing here: there's nothing to scroll.
        show { Column {
            Column(Modifier.height(400.dp).testTag("area").elastic().verticalScroll(rememberScrollState())) { repeat(3) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) } }
            Box(Modifier.height(400.dp).testTag("empty").elasticArea()) { Box(Modifier.size(50.dp).testTag("note")) }
        } }
        pull(y = 250f)
        assertTrue(bounds("row2").top > 103f)
        letGo()
        assertEquals(100f, bounds("row2").top, 0.5f)
        rule.onNodeWithTag("empty").performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, -25f)) } }
        assertTrue("pulled up from the bottom: ${bounds("note")}", bounds("note").height > 51f)
        rule.onNodeWithTag("empty").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(400f, bounds("note").top, 0.5f)
    }

    @Test fun rowsStretchSideways() {
        show { Row(Modifier.testTag("area").elastic(vertical = false).horizontalScroll(rememberScrollState())) {
            repeat(12) { Box(Modifier.size(80.dp).testTag("chip$it")) }
        } }
        pull(x = 200f)
        assertTrue(bounds("chip3").left > 243f)
        assertEquals("not taller", 80f, bounds("chip3").height, 0.1f)
        letGo()
        assertEquals(240f, bounds("chip3").left, 0.5f)
    }

    @Test fun aFlingBouncesOffTheEnd() {
        val state = LazyListState()
        show { LazyColumn(Modifier.fillMaxSize().testTag("area").elastic(), state = state) { items(40) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) } } }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("area").performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, -70f), delayMillis = 8) }; up() }
        var most = 0f
        repeat(400) {
            rule.mainClock.advanceTimeByFrame()
            if (!state.canScrollForward) most = maxOf(most, bounds("row39").height - 50f)
        }
        assertTrue("it swelled as it hit the end: $most", most > 0.3f)
        assertEquals("and came to rest", 50f, bounds("row39").height, 0.01f)
        assertEquals(800f, bounds("row39").bottom, 0.5f)
    }

    @Test fun aSheetKeepsThePullThatClosesIt() {
        var sheet = 0f
        val outer = object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { sheet += available.y; return available }
        }
        show { Box(Modifier.nestedScroll(outer)) { Column(Modifier.height(400.dp).testTag("area").elastic(atStart = false).verticalScroll(rememberScrollState())) {
            repeat(20) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) }
        } } }
        pull(y = 150f)
        assertTrue("the sheet gets it: $sheet", sheet > 80f)
        assertEquals(50f, bounds("row1").height, 0.01f)
        letGo()
    }

    @Test fun reduceMotionTurnsItOff() {
        show(reduce = true) { Column(Modifier.fillMaxSize().testTag("area").elastic().verticalScroll(rememberScrollState())) {
            repeat(3) { Box(Modifier.size(100.dp, 50.dp).testTag("row$it")) }
        } }
        pull(y = 300f)
        assertEquals(100f, bounds("row2").top, 0.01f)
        letGo()
    }

    @Test fun rubberGetsHarder() {
        val e = Elastic(vertical = true, atStart = true, scope = CoroutineScope(Dispatchers.Unconfined)).apply { extent = 2000 }
        val limit = 2000 * Elastic.MOST
        assertEquals(0f, e.shown(0f), 0f)
        assertTrue("follows closely at first", e.shown(40f) in 18f..22f)
        assertTrue(e.shown(400f) - e.shown(300f) < e.shown(100f) - e.shown(0f))
        assertTrue("never past its limit", e.shown(100_000f) <= limit)
        for (v in listOf(-500f, -20f, 1f, 90f, 700f)) assertEquals(v, e.raw(e.shown(v)), 0.5f)
    }
}
