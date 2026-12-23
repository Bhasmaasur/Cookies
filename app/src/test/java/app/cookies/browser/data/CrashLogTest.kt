package app.cookies.browser.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogTest {
    @Test fun spotsGlassCrashes() {
        assertTrue(CrashLog.isGlassCrash("java.lang.IllegalStateException\n\tat com.kyant.backdrop.DrawBackdropNode.draw(Unknown)"))
        assertTrue(CrashLog.isGlassCrash("at android.graphics.RuntimeShader.<init>(RuntimeShader.java:10)"))
        assertFalse(CrashLog.isGlassCrash("java.lang.NullPointerException\n\tat app.cookies.browser.BrowserController.load"))
    }
}
