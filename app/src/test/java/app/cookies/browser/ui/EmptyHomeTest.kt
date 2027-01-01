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

    /** The home page while the Earth is turned, one picture at a time. */
    @Test fun film() {
        val turn = Turn(Place(20f, 82.5f))
        val look = CookieIcon.Sky.look
        val time = java.time.Instant.parse("2027-01-02T12:00:00Z").toEpochMilli()
        rule.setContent {
            CookiesTheme(false, false, accentOf(ColourCode.DEFAULT_ACCENT, look, false), serifHeadings = false, look = look) {
                HomeContent("Evening", null, null, 0, 0, 0, showStats = false, barAtTop = true, barAtBottom = true, turn = turn, now = { time })
            }
        }
        rule.waitForIdle()
        val r = 290f
        var n = 0
        fun frame() = rule.runOnUiThread {
            java.io.File("build/film").mkdirs()
            val whole = rule.activity.picture()
            val w = rule.activity.window.decorView.width; val h = rule.activity.window.decorView.height
            val small = Bitmap.createScaledBitmap(Bitmap.createBitmap(whole, 0, 0, w, h), 540, 540 * h / w, true)
            java.io.FileOutputStream("build/film/%03d.jpg".format(n++)).use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        }
        fun turned(frames: Int, x: Float, y: Float) {
            // Starts and ends gently, as a hand does.
            fun way(i: Int): Float { val t = i / frames.toFloat(); return t * t * (3 - 2 * t) }
            for (i in 1..frames) {
                rule.runOnUiThread { turn.move(androidx.compose.ui.geometry.Offset(x * (way(i) - way(i - 1)), y * (way(i) - way(i - 1))), r) }
                rule.waitForIdle(); frame()
            }
        }
        repeat(20) { frame() }
        turned(45, 340f, 20f); repeat(8) { frame() }
        turned(45, 380f, -60f); repeat(8) { frame() }
        turned(40, 120f, 260f); repeat(6) { frame() }
        turned(60, -840f, -220f); repeat(25) { frame() }
    }
}
