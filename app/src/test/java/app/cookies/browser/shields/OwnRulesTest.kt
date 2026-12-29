package app.cookies.browser.shields

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What you hid on pages, inside your own rules. */
@RunWith(RobolectricTestRunner::class)
class OwnRulesTest {
    private val promo = HiddenPart("paper.example", "div.promo", true)

    @Test fun aPartIsSwitchedOffWithoutLosingItsPlace() {
        val text = "||bad.example^\npaper.example##div.promo\n@@||good.example^"
        val off = OwnRules.put(text, promo.copy(on = false))
        assertEquals("||bad.example^\n! off: paper.example##div.promo\n@@||good.example^", off)
        assertEquals(listOf(promo.copy(on = false)), OwnRules.parts(off))
        assertEquals(text, OwnRules.put(off, promo))
        assertEquals("||bad.example^\n@@||good.example^", OwnRules.drop(off, promo))
        assertEquals("paper.example##div.promo", OwnRules.put("", promo))
        assertEquals("once is enough", text, OwnRules.put(text, promo))
    }

    @Test fun switchedOffItHidesNothing() {
        fun css(text: String) = FilterEngine().apply { addLists(emptyList(), listOf(text)) }.siteCss("paper.example")
        assertTrue("div.promo" in css(promo.rule))
        assertFalse("div.promo" in css(OwnRules.put(promo.rule, promo.copy(on = false))))
    }

    @Test fun onlyPartsOfPagesAreParts() {
        val text = listOf("paper.example##+js(rmnt, x)", "##.ad", "paper.example#@#.ad", "! a note", "a.example,b.example##.x", "||x.example^", "paper.example##^script", "paper.example##.y:has-text(Ad)").joinToString("\n")
        assertEquals(listOf(".y:has-text(Ad)"), OwnRules.parts(text).map { it.selector })
        assertEquals(6, OwnRules.others(text))
        // Hiding that a style can do is read apart from the lists, so switching it needs nothing else.
        assertEquals(text, OwnRules.beyondHiding(text + "\n" + promo.rule))
        assertFalse(OwnRules.isPlain(OwnRules.parts(text).single())); assertTrue(OwnRules.isPlain(promo))
    }

    @Test fun aFileIsAdded() {
        val had = "paper.example##div.promo\n||bad.example^"
        val file = "\uFEFF[Adblock Plus 2.0]\r\n! Hidden with Cookies\r\n! off: paper.example##div.promo\r\n! off: b.example##.x > a\r\n||bad.example^\r\nThis is a sentence in a letter\r\nc.example##.ad box\r\n\r\n@@||good.example^\r\n"
        val (all, n) = OwnRules.merge(had, file)
        assertEquals("$had\n! off: b.example##.x > a\nc.example##.ad box\n@@||good.example^", all)
        assertEquals(3, n)
        assertEquals("twice adds nothing", all to 0, OwnRules.merge(all, file))
        assertEquals("" to 0, OwnRules.merge("", "Dear reader,\nhow are you?"))
    }

    @Test fun namesGoWithTheirParts() {
        val names = mapOf(promo.rule to "Picture: Sale", "gone.example##.x" to "Old")
        val json = OwnRules.namesText(names, OwnRules.put("", promo))
        assertEquals(mapOf(promo.rule to "Picture: Sale"), OwnRules.names(json))
        assertEquals("Picture: Sale", OwnRules.parts(promo.rule, OwnRules.names(json)).single().name)
        assertEquals(emptyMap<String, String>(), OwnRules.names("nonsense"))
    }
}
