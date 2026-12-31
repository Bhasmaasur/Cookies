package app.cookies.browser.ui

import android.app.Application
import android.content.pm.PackageManager
import app.cookies.browser.accounts.AccountProvider
import app.cookies.browser.accounts.ProfilePicture
import app.cookies.browser.data.*
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.worn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PersonalizationTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Test fun splitRestoresWithoutLosingOriginalToolbarPosition() {
        val s = Settings(context)
        s.splitToolbar = false
        s.toolbarOnTop = false
        assertFalse(s.addressAtTop)
        s.splitToolbar = true
        val restored = Settings(context)
        assertTrue(restored.addressAtTop)
        assertFalse(restored.actionsAtTop)
        val backup = restored.exportJson()
        restored.splitToolbar = false
        assertFalse(restored.addressAtTop)
        restored.importJson(backup)
        assertTrue(restored.splitToolbar)
        restored.splitToolbar = false
        restored.toolbarOnTop = true
        assertTrue(restored.actionsAtTop)
    }

    @Test fun aChosenBackgroundNeverTurnsNightOrDarkBright() {
        fun page(chosen: Long, dark: Boolean, night: Boolean, inDark: Boolean = false) = browserColors(
            dark, night, Color(0xFFC05308), BackgroundTone.DEFAULT, customBackground = worn(Color(chosen), dark, inDark), look = CookieIcon.Sunflower.look,
        )
        for (chosen in listOf(0xFFFFFFE0, 0xFFF3E8FF, 0xFF12A34F, 0xFFFFFFFF, 0xFF777777, 0xFF101025, 0xFF000000, 0xFFC05308)) {
            val at = Integer.toHexString(chosen.toInt())
            assertEquals("$at: Night is black", Color.Black, page(chosen, dark = true, night = true).background)
            val dark = page(chosen, dark = true, night = false)
            assertTrue("$at: Dark is dark", dark.isDark && dark.background.luminance() < 0.05f)
            assertEquals("$at: Light wears just what was picked in it", Color(chosen), page(chosen, dark = false, night = false).background)
        }
        assertEquals("a deep colour is Dark's own", Color(0xFF101025), page(0xFF101025, dark = true, night = false, inDark = true).background)
        val light = page(0xFF101025, dark = false, night = false, inDark = true)
        assertTrue("and pale in Light", !light.isDark && light.background.luminance() > 0.7f)
        assertTrue("still blue", light.background.blue > light.background.red)
    }

    @Test fun offlineReadingsRotateOnReopenAndRememberProgress() {
        val scope = CoroutineScope(Job().apply { cancel() })
        fun store() = QuoteStore(context, OkHttpClient(), scope)
        val q = store()
        q.showIfPending(false)
        assertNull(q.current)
        q.showIfPending(true)
        val first = requireNotNull(q.current)
        assertFalse(first.meaning.isNullOrBlank())
        q.showIfPending(true)
        assertEquals(first, q.current)
        q.onStart()
        q.showIfPending(true)
        assertTrue(requireNotNull(q.current).lesson)
        val again = store()
        again.showIfPending(true)
        assertTrue(again.current in QuoteStore.builtIn)
        again.onAppOpened(true)
        assertNotEquals(first, again.current)
        assertTrue(requireNotNull(again.current).author.contains("Veda"))
        assertTrue(HomeReadings.verses.any { it.author.contains("Upanishad") })
    }

    @Test fun profilePhotoRequiresTheMatchingSignedInProviderAndAddress() {
        val p = AccountProvider.GOOGLE
        val a = Account("x", p, "user@example.org", signedIn = true)
        assertEquals(p, ProfilePicture.provider("https://myaccount.google.com/"))
        assertNull(ProfilePicture.provider("https://myaccount.google.com.example.org/"))
        assertNull(ProfilePicture.provider("http://mail.google.com/"))
        assertNull(ProfilePicture.provider("https://accounts.google.com/ServiceLogin"))
        assertFalse(ProfilePicture.matches(a, AccountProvider.YAHOO, a.email))
        assertFalse(ProfilePicture.matches(a.copy(signedIn = false), p, a.email))
        assertFalse(ProfilePicture.matches(a.copy(syncPhoto = false), p, a.email))
        assertFalse(ProfilePicture.matches(a, p, "other@example.org"))
        assertTrue(ProfilePicture.matches(a, p, "USER@example.org"))
        val url = "https://lh3.googleusercontent.com/a-/sample42=s96-c"
        assertTrue(ProfilePicture.publicThumbnail(p, url))
        assertFalse(ProfilePicture.publicThumbnail(p, url + "?query=bad"))
        assertFalse(ProfilePicture.publicThumbnail(AccountProvider.MICROSOFT, url))
        assertFalse(ProfilePicture.publicThumbnail(p, url.replace(".com/", ".com.evil.invalid/")))
        // What Google's bar has at the top of its pages, 32 dots wide.
        val bar = "https://lh3.googleusercontent.com/ogw/AF2bZy_x-1=s32-c-mo"
        assertTrue(ProfilePicture.publicThumbnail(p, bar))
        assertEquals("https://lh3.googleusercontent.com/ogw/AF2bZy_x-1=s192-c", ProfilePicture.sharp(bar))
        assertFalse(ProfilePicture.publicThumbnail(p, "https://lh3.googleusercontent.com/d/a-file-of-somebody"))
        // Gmail takes no notice of dots; others do.
        assertTrue(ProfilePicture.matches(a.copy(email = "firstlast@gmail.com"), p, "First.Last@gmail.com"))
        assertFalse(ProfilePicture.matches(a.copy(email = "firstlast@example.org"), p, "first.last@example.org"))
    }

    /** Google's list as Chrome gets it: field 1 of the whole is an account, with its texts under numbers of their own. */
    private fun list(vararg accounts: List<String>): String {
        fun text(field: Int, b: ByteArray) = byteArrayOf((field shl 3 or 2).toByte()) + (if (b.size < 128) byteArrayOf(b.size.toByte()) else byteArrayOf((b.size and 127 or 128).toByte(), (b.size shr 7).toByte())) + b
        val all = accounts.fold(ByteArray(0)) { sum, texts ->
            sum + text(1, texts.foldIndexed(byteArrayOf(0x50, 1)) { i, one, t -> one + text(i + 2, t.toByteArray()) } + byteArrayOf(0x58, 0))
        }
        return android.util.Base64.encodeToString(all, android.util.Base64.NO_WRAP)
    }

    @Test fun googlesListOfAccountsIsRead() {
        val photo = "https://lh3.googleusercontent.com/a/ACg8oc_Abc-1=s96-c"
        fun read(s: String) = app.cookies.browser.accounts.GoogleAccounts.read(s)
        val found = read(list(listOf("Asha Rao", "asha@gmail.com", photo, "1234567"), listOf("Zo\u00eb", "z@example.org", "", "99")))!!
        assertEquals(listOf(setOf("asha@gmail.com"), setOf("z@example.org")), found.map { it.emails })
        assertEquals(listOf(photo, null), found.map { it.photo })
        // The form it had before.
        val old = read("""["gaia.l.a.r",[["gaia.l.a",1,"Asha Rao","asha@gmail.com","$photo",1,1,0,null,1,"1234567"]]]""")!!.single()
        assertEquals(photo, old.photo); assertEquals(setOf("asha@gmail.com"), old.emails)
        assertEquals(0, read("""["gaia.l.a.r",[]]""")!!.size)
        // A picture from anywhere else isn't fetched.
        assertNull(read(list(listOf("A", "a@gmail.com", "https://evil.example/a.jpg")))!!.single().photo)
        for (junk in listOf("<!doctype html><title>Sign in</title>", "[1,", "%%%")) assertTrue(junk, read(junk).isNullOrEmpty())
    }

    @Test fun photoChoiceSurvivesRestartIncludingOldGalleryImages() {
        val a = Account("x", AccountProvider.GOOGLE, "u@example.org", photo = "local.jpg")
        assertFalse(a.syncPhoto)
        for (choice in listOf(a, a.copy(syncPhoto = true), a.copy(photo = null, syncPhoto = false))) {
            val text = AccountStore.encode(listOf(choice), choice.id, emptySet())
            assertEquals(choice, AccountStore.decode(text).first.single())
        }
    }

    @Test fun ownColoursMakeWayForALookAndComeBack() {
        val s = Settings(context)
        s.wear(null)
        assertNull(s.ownColours)
        s.themeMode = ThemeMode.LIGHT
        s.backgroundPickedDark = true
        s.accent = "#12A34F"
        s.backgroundName = "#FFFFE0"
        s.matchPhotoColors = true
        val own = s.ownColours
        assertNotNull(own)
        s.wear(null)
        assertNull(s.ownColours)
        assertEquals("caramel", s.accent)
        s.wear(own)
        assertEquals("#12A34F", s.accent)
        assertEquals("#FFFFE0", s.backgroundName)
        assertTrue(s.matchPhotoColors)
        assertTrue(s.backgroundPickedDark)
    }

    @Test fun launcherArtworkAndEntryPointsAgree() {
        val pm = context.packageManager
        assertEquals(81, CookieIcon.entries.size)
        for (style in CookieIcon.entries) {
            assertNotNull(context.getDrawable(style.art))
            @Suppress("DEPRECATION")
            val entry = pm.getActivityInfo(style.component(context), PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals("app.cookies.browser.MainActivity", entry.targetActivity)
            assertTrue(entry.exported)
            assertEquals(style == CookieIcon.Sky, entry.enabled)
        }
    }

    @Test @Config(sdk = [34]) fun launcherSwitchKeepsOnlyOneEntryEnabled() {
        assertEquals("the logo, before any is chosen", CookieIcon.Sky, CookieIcon.active(context))
        for (choice in CookieIcon.entries.reversed()) {
            choice.activate(context)
            assertEquals(choice, CookieIcon.active(context))
            assertEquals(1, CookieIcon.entries.count {
                context.packageManager.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            })
        }
    }

    private fun set(entry: String, state: Int) =
        context.packageManager.setComponentEnabledSetting(android.content.ComponentName(context, "app.cookies.browser.launcher.$entry"), state, PackageManager.DONT_KILL_APP)
    private fun seen(name: String) = Settings.open(context).edit().putString("app_icon", name).commit()
    private fun on() = CookieIcon.entries.map { it.component(context).className.substringAfterLast('.') }.filter {
        val c = android.content.ComponentName(context, "app.cookies.browser.launcher.$it")
        when (context.packageManager.getComponentEnabledSetting(c)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> it == "Classic"
            else -> false
        }
    }

    /** The update that made Sky the logo, for someone who never chose an icon, with the logo of 2.1 and with Sunflower, the one after it. */
    @Test @Config(sdk = [34]) fun theNewLogoForWhoeverNeverChoseOne() {
        for (before in listOf("Classic", "Sunflower")) {
            seen(before)
            assertEquals(before, CookieIcon.Sky, CookieIcon.active(context))
            assertEquals("the entry on the home screen stays", listOf("Classic"), on())
        }
    }

    /** Whoever tried others and went back to the logo has the logo, so they get the new one as well. */
    @Test @Config(sdk = [34]) fun theNewLogoForWhoeverWentBackToTheLogo() {
        Settings.open(context).edit().putBoolean("app_icon_sunflower", true).commit()
        seen("Sunflower"); set("Classic", PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        assertEquals(CookieIcon.Sky, CookieIcon.active(context))
        assertEquals(listOf("Classic"), on())
        // Sunflower is an icon like the others now.
        CookieIcon.Sunflower.activate(context)
        assertEquals(CookieIcon.Sunflower, CookieIcon.active(context))
        assertEquals(listOf("Sunflower"), on())
        CookieIcon.Sky.activate(context)
        assertEquals(CookieIcon.Sky, CookieIcon.active(context))
        assertEquals(listOf("Classic"), on())
    }

    /** Another icon stays, whatever the logo is. */
    @Test @Config(sdk = [34]) fun anotherIconStaysWhenTheLogoChanges() {
        Settings.open(context).edit().putBoolean("app_icon_sunflower", true).commit()
        seen("Ocean"); set("Ocean", PackageManager.COMPONENT_ENABLED_STATE_ENABLED); set("Classic", PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        assertEquals(CookieIcon.Ocean, CookieIcon.active(context))
        assertEquals(listOf("Ocean"), on())
    }

    /** For someone who went back to Golden after trying others: it was their choice, so it stays. */
    @Test @Config(sdk = [34]) fun goldenStaysForWhoeverChoseIt() {
        seen("Classic"); set("Classic", PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        assertEquals(CookieIcon.Classic, CookieIcon.active(context))
        assertEquals(listOf("Golden"), on())
        // And from then on the logo can be chosen like any other, and stays.
        CookieIcon.Sky.activate(context)
        assertEquals(CookieIcon.Sky, CookieIcon.active(context))
        assertEquals(listOf("Classic"), on())
        assertEquals(CookieIcon.Sky, CookieIcon.active(context))
    }

    /** For someone who chose Sunflower before it was the logo for a while: nothing moves, and only one entry is ever on. */
    @Test @Config(sdk = [34]) fun sunflowerChosenEarlierKeepsItsEntry() {
        seen("Sunflower"); set("Sunflower", PackageManager.COMPONENT_ENABLED_STATE_ENABLED); set("Classic", PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        assertEquals(CookieIcon.Sunflower, CookieIcon.active(context))
        assertEquals(listOf("Sunflower"), on())
        CookieIcon.Ocean.activate(context)
        assertEquals(CookieIcon.Ocean, CookieIcon.active(context))
        assertEquals(listOf("Ocean"), on())
        CookieIcon.Sunflower.activate(context)
        assertEquals(listOf("Sunflower"), on())
    }
}
