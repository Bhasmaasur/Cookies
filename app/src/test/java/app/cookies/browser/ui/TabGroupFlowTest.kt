package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Tab groups, through the real activity: dropping a tab on another, picking tabs, colours, Undo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class TabGroupFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(seconds: Int = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds * 4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
        compose.waitForIdle()
    }

    private fun start(): Pair<ActivityScenario<MainActivity>, BrowserController> {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        return s to c!!
    }

    @Test fun droppingATabOnAnotherGroupsThem() {
        val (s, ctl) = start()
        s.onActivity {
            ctl.current!!.let { ctl.load(it, "https://a.example/") }
            ctl.newTab("https://b.example/", select = false)
            ctl.newTab("https://c.example/", select = false)
        }
        idle()
        val (a, b, c) = ctl.tabs.toList()
        s.onActivity { ctl.groupTogether(c, a) }
        val g = ctl.group(a.groupId)!!
        assertEquals("the dropped tab joins, just after the other", listOf(a, c, b), ctl.tabs.toList())
        assertEquals(g.id, c.groupId)
        // Onto a group card: it joins the group, after its tabs.
        s.onActivity { ctl.dropIntoGroup(b, g) }
        assertEquals(listOf(a, c, b), ctl.tabs.toList())
        assertEquals(3, ctl.tabsIn(g).size)
        // Undo puts it all back.
        val undo = ctl.message!!
        s.onActivity { undo.action!!.invoke() }
        assertNull(b.groupId)
        assertEquals(2, ctl.tabsIn(g).size)
        s.close()
    }

    @Test fun pickedTabsMakeOneGroupWhereTheFirstWas() {
        val (s, ctl) = start()
        s.onActivity {
            ctl.current!!.let { ctl.load(it, "https://a.example/") }
            listOf("b", "c", "d").forEach { n -> ctl.newTab("https://$n.example/", select = false) }
        }
        idle()
        val (a, b, c, d) = ctl.tabs.toList()
        var made: app.cookies.browser.browser.TabGroup? = null
        s.onActivity { made = ctl.groupTabs(listOf(d, b)) }
        assertEquals(listOf(a, b, d, c), ctl.tabs.toList())
        assertEquals(listOf(b, d), ctl.tabsIn(made!!))
        // Colour and name, kept with the session.
        s.onActivity { ctl.setGroupColor(made!!, 4); ctl.renameGroup(made!!, "Reading") }
        assertEquals(4, made!!.color)
        s.onActivity { ctl.setGroupColor(made!!, 9) }
        assertTrue("always one of the six", made!!.color in 0 until app.cookies.browser.GROUP_COLORS)
        s.close()
    }

    @Test fun closingPickedTabsCanBeUndone() {
        val (s, ctl) = start()
        s.onActivity {
            ctl.current!!.let { ctl.load(it, "https://a.example/") }
            ctl.newTab("https://b.example/", select = false)
            ctl.newTab("https://c.example/", select = false)
        }
        idle()
        val (a, b, c) = ctl.tabs.toList()
        s.onActivity { ctl.groupTabs(listOf(b, c)) }
        val gid = b.groupId
        s.onActivity { ctl.closeTabs(listOf(a, c)) }
        idle()
        assertEquals(listOf(b), ctl.tabs.toList())
        val undo = ctl.message!!
        assertEquals("2 tabs closed", undo.text)
        s.onActivity { undo.action!!.invoke() }
        idle()
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), ctl.tabs.map { it.pendingUrl ?: it.url })
        assertEquals("back in its group", gid, ctl.tabs[2].groupId)
        s.close()
    }

    @Test fun aLinkFromAGroupedTabOpensInTheGroup() {
        val (s, ctl) = start()
        s.onActivity { ctl.current!!.let { ctl.load(it, "https://a.example/") } }
        idle()
        val a = ctl.current!!
        s.onActivity { ctl.groupTabs(listOf(a)) }
        s.onActivity { ctl.openInNewTab("https://a.example/next", select = false) }
        val opened = ctl.tabs.last()
        assertEquals(a.groupId, opened.groupId)
        assertTrue(ctl.message!!.text.startsWith("Opened in"))
        s.close()
    }
}
