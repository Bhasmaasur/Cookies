package app.cookies.browser.ui

import android.app.Application
import android.content.pm.PackageManager
import app.cookies.browser.accounts.AccountProvider
import app.cookies.browser.accounts.ProfilePicture
import app.cookies.browser.data.*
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

    @Test fun systemColourNeverFollowsYouIntoNight() {
        val s = Settings(context)
        s.themeMode = ThemeMode.SYSTEM
        s.backgroundName = "#FFFFE0"
        s.accent = "#12A34F"
        s.themeMode = ThemeMode.NIGHT
        assertNull(s.customBackground)
        assertEquals(0xFF000000, s.backgroundTone.argb(true, true))
        assertEquals("#12A34F", s.accent)
        s.backgroundName = "#101025"
        val restored = Settings(context)
        assertEquals("#101025", restored.backgroundName)
        restored.themeMode = ThemeMode.SYSTEM
        assertEquals("#FFFFE0", restored.backgroundName)
        restored.themeMode = ThemeMode.NIGHT
        assertEquals("#101025", restored.backgroundName)
        restored.backgroundTone = BackgroundTone.DEFAULT
        assertNull(restored.customBackground)
        restored.themeMode = ThemeMode.SYSTEM
        assertEquals("#FFFFE0", restored.backgroundName)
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
        s.themeMode = ThemeMode.NIGHT
        s.backgroundName = "#101025"
        s.themeMode = ThemeMode.LIGHT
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
        s.themeMode = ThemeMode.NIGHT
        assertEquals("#101025", s.backgroundName)
    }

    @Test fun launcherArtworkAndEntryPointsAgree() {
        val pm = context.packageManager
        assertEquals(80, CookieIcon.entries.size)
        for (style in CookieIcon.entries) {
            assertNotNull(context.getDrawable(style.art))
            @Suppress("DEPRECATION")
            val entry = pm.getActivityInfo(style.component(context), PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals("app.cookies.browser.MainActivity", entry.targetActivity)
            assertTrue(entry.exported)
            assertEquals(style == CookieIcon.Classic, entry.enabled)
        }
    }

    @Test @Config(sdk = [34]) fun launcherSwitchKeepsOnlyOneEntryEnabled() {
        assertEquals("the first icon, before any is chosen", CookieIcon.Classic, CookieIcon.active(context))
        for (choice in CookieIcon.entries.reversed()) {
            choice.activate(context)
            assertEquals(choice, CookieIcon.active(context))
            assertEquals(1, CookieIcon.entries.count {
                context.packageManager.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            })
        }
    }
}
