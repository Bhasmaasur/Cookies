package app.cookies.browser.data

import android.app.Application
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.ui.AddressRow
import app.cookies.browser.ui.addressRows
import app.cookies.browser.ui.emphasized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrivacyDefaultsTest {
    @Test fun perDeviceChoicesAreNotImported() {
        val settings = Settings(RuntimeEnvironment.getApplication())
        val backup = JSONObject().put("search_suggestions", true).put("check_app_updates", true)
            .put("predict_connections", true).put("ask_before_download", false)
            .put("show_quotes", true).put("https_upgrade", false).put("block_3p_cookies", false)
        assertEquals(0, settings.importJson(backup))
        assertFalse(settings.checkAppUpdates || settings.searchSuggestions || settings.predictConnections || settings.showQuotes)
        assertTrue(settings.askBeforeDownload && settings.httpsUpgrade && settings.blockThirdPartyCookies)
        assertFalse(settings.exportJson().has("check_app_updates"))
    }

    @Test fun privateEditorShowsOnlyWhatWasTyped() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val history = HistoryStore(RuntimeEnvironment.getApplication(), scope)
            val engine = SearchEngine.DUCKDUCKGO
            history.record(engine.searchUrl("garden plants"), "Garden plants")
            history.record("https://garden.example/", "Garden")
            fun rows(q: String) = addressRows(q, engine, history, listOf("garden light"), true, true)
            assertTrue(rows("").isEmpty())
            assertEquals(AddressRow.Kind.TYPED, rows("garden").single().kind)
            assertEquals("garden", rows("garden").single().value)
            assertEquals(AddressRow.Kind.ADDRESS, rows("garden.example").single().kind)
        } finally { scope.cancel() }
    }

    @Test fun unicodeLowercaseExpansionDoesNotChangeTheDisplayedWord() {
        assertEquals("İ", emphasized("İ", "İ").text)
    }
}
