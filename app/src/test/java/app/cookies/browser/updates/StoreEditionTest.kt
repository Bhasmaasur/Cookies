package app.cookies.browser.updates

import app.cookies.browser.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreEditionTest {
    /** Google's library belongs in the edition that Google Play hands out, and nowhere else. */
    @Test fun onlyTheGooglePlayEditionHoldsGooglesUpdateLibrary() {
        val there = runCatching { Class.forName("com.google.android.play.core.appupdate.AppUpdateManager") }.isSuccess
        assertEquals(BuildConfig.PLAY_BUILD, there)
    }
}
