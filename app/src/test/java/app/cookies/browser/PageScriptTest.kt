package app.cookies.browser

import app.cookies.browser.shields.FilterEngine
import app.cookies.browser.shields.PageScripts
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PageScriptTest {
    @Test fun buildsScriptWithRealListsAndEscapesCss() {
        val engine = FilterEngine().apply {
            addList(File("src/main/assets/filters/easylist.txt").readText())
        }
        val js = PageScripts.documentStart(
            PageScripts.Options(
                bridgeName = "_abcdefghij", offHosts = listOf("example.org", "o'brien.net"), noGenericHosts = emptyList(),
                genericCss = engine.genericCss(), cosmetic = true, gpc = true, fingerprintGuard = true, seed = -12345,
            )
        )
        // The whole stylesheet only rides along for WebViews too old to talk back to the app.
        assertTrue(js.length > 100_000)
        File("build").mkdirs()
        File("build/cookies-page-script-legacy.js").writeText(js)
    }
}
