package app.cookies.browser

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The app is called Cookies, everywhere: its code, resources and manifest never use its old name
 * (Android's Recents showed it while the launcher entry kept it). Blocklists are left out: the
 * ad and tracker domains in them are other people's sites.
 */
class NoOldNameTest {
    @Test fun theOldNameIsGone() {
        val main = File("src/main")
        val old = Regex("(?i)(?<![a-z])" + "em" + "ber") // spelled in two, so this file passes itself
        val hits = main.walkTopDown()
            .filter { it.isFile && !it.path.contains("assets/filters") && it.extension in setOf("kt", "xml", "java", "json", "txt", "pro") }
            .flatMap { f -> f.readLines().withIndex().filter { old.containsMatchIn(it.value) }.map { "${f.path}:${it.index + 1}: ${it.value.trim()}" } }
            .toList()
        assertEquals(emptyList<String>(), hits)
    }
}
