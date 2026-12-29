package app.cookies.browser.shields

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The big domain lists are read once and kept ready: with those, the same hosts are blocked as with the lists themselves. */
class DomainListsTest {
    private val list = "[Adblock Plus]\n! Title: x\n||ads.example^\n||Tracker.Example^\n||ads.example^\n||cdn.example^\$third-party\n@@||ok.ads.example^\n# note\n127.0.0.1 old.example\n"
    private fun read(vararg texts: String) = DomainLists.Reading().apply { texts.forEach { read(it.reader().buffered()) } }.done()
    private fun blocks(e: FilterEngine, host: String) = e.shouldBlock(FilterRequest("https://$host/x", host, "news.example", ResourceType.UNKNOWN))

    @Test fun keptReadyTheyBlockTheSame() {
        val file = File.createTempFile("domains", ".bin").apply { deleteOnExit() }
        read(list).save(file, 7L)
        val again = DomainLists.load(file, 7L)!!
        assertArrayEquals(read(list).hashes, again.hashes)
        assertEquals(read(list).lines, again.lines)
        val whole = FilterEngine().apply { addLists(listOf("||small.example^")); addDomainList(list.reader().buffered()); freeze() }
        val quick = FilterEngine().apply { addLists(listOf("||small.example^")); addDomains(again); freeze() }
        assertEquals(whole.networkRules, quick.networkRules)
        for (e in listOf(whole, quick)) {
            for (h in listOf("ads.example", "eu.ads.example", "tracker.example", "cdn.example", "old.example", "small.example")) assertTrue(h, blocks(e, h))
            assertFalse(blocks(e, "ok.ads.example"))
            assertFalse(blocks(e, "example.org"))
        }
    }

    @Test fun otherOrDamagedListsAreReadAgain() {
        val file = File.createTempFile("domains", ".bin").apply { deleteOnExit() }
        read(list).save(file, 7L)
        assertNull("the lists changed", DomainLists.load(file, 8L))
        val bytes = file.readBytes()
        file.writeBytes(bytes.copyOf(24))
        assertNull("cut off", DomainLists.load(file, 7L))
        file.writeBytes(bytes.copyOf().also { it[16] = 0x7f })
        assertNull("out of order", DomainLists.load(file, 7L))
        file.writeBytes(ByteArray(0))
        assertNull(DomainLists.load(file, 7L))
    }
}
