package app.cookies.browser

import app.cookies.browser.browser.ScrollMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Back and Forward take you to where you were on a page that had to be built again. */
class BackForwardTest {
    private var clock = 0L
    private val m = ScrollMemory(capacity = 3) { clock }

    @Test fun backToARebuiltPageReturnsToYourPlace() {
        m.remember("https://news.example/list", 4200)
        m.goingTo("https://news.example/list")
        assertNull("a redirect on the way isn't the page", m.onHello("https://news.example/redirect", kept = false))
        assertEquals(4200, m.onHello("https://news.example/list", kept = false))
        assertNull("only once", m.onHello("https://news.example/list", kept = false))
    }

    @Test fun aPageKeptAsItWasIsLeftAlone() {
        m.remember("https://news.example/list", 4200)
        m.goingTo("https://news.example/list")
        assertNull(m.onHello("https://news.example/list", kept = true))
    }

    @Test fun nothingToDoAtTheTopOrForUnknownPages() {
        m.remember("https://news.example/a", 0)
        m.goingTo("https://news.example/a")
        assertNull(m.onHello("https://news.example/a", kept = false))
        m.goingTo("https://never.example/")
        assertNull(m.onHello("https://never.example/", kept = false))
        m.goingTo(null)
        assertNull(m.onHello("https://news.example/a", kept = false))
    }

    @Test fun fragmentsDontMatterAndOldRequestsExpire() {
        m.remember("https://wiki.example/Page#History", 900)
        assertEquals(900, m.positionOf("https://wiki.example/Page"))
        m.goingTo("https://wiki.example/Page#Top")
        clock += 31_000
        assertNull("too late: the page must have opened another way", m.onHello("https://wiki.example/Page", kept = false))
    }

    @Test fun keepsOnlyTheRecentPages() {
        m.remember("https://a.example/", 100); m.remember("https://b.example/", 200)
        m.remember("https://c.example/", 300); m.remember("https://d.example/", 400)
        assertEquals(0, m.positionOf("https://a.example/"))
        assertEquals(400, m.positionOf("https://d.example/"))
    }
}
