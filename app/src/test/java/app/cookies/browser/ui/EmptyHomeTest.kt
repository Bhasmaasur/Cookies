package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.cookies.browser.data.ColourCode
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.CookiesTheme
import app.cookies.browser.ui.theme.accentOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The page behind the Earth, for laying another drawing on it. Only on this branch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi", application = android.app.Application::class)
class EmptyHomeTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private fun page(dark: Boolean, name: String) {
        val look = CookieIcon.Sky.look
        rule.setContent { CookiesTheme(dark, false, accentOf(ColourCode.DEFAULT_ACCENT, look, dark), look = look) { Box(Modifier.fillMaxSize().background(Cookies.colors.background).homeLight(true)) } }
        rule.waitForIdle()
        rule.runOnUiThread {
            java.io.File("build/pictures").mkdirs()
            java.io.FileOutputStream("build/pictures/$name.png").use { rule.activity.picture().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    @Test fun light() = page(false, "empty-light")
    @Test fun dark() = page(true, "empty-dark")
}
