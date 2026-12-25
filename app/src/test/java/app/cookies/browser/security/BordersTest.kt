package app.cookies.browser.security

import android.app.Application
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BordersTest {
    private val me = "io.github.bhasmaasur.cookies.browser"
    private fun parse(s: String) = Intent.parseUri(s, Intent.URI_INTENT_SCHEME)

    @Test fun pagesOnlyReachScreensMadeForTheWeb() {
        val call = Borders.outgoing(Intent(Intent.ACTION_VIEW, Uri.parse("tel:123")), me)!!
        assertTrue(Intent.CATEGORY_BROWSABLE in call.categories)
        val own = Borders.outgoing(Intent(Intent.ACTION_VIEW, Uri.parse("someapp://settings/reset")), me)!!
        assertTrue("another app's private screens stay private", Intent.CATEGORY_BROWSABLE in own.categories)
        val aimed = Borders.outgoing(parse("intent://x#Intent;scheme=someapp;component=com.other.app/.Secret;launchFlags=0x43;end"), me)!!
        assertNull(aimed.component)
        assertEquals("no permissions handed over", 0, aimed.flags)
        assertNull(aimed.selector)
    }

    @Test fun nothingInsideThePhoneOrCookiesItself() {
        for (u in listOf("content://$me.updates/updates/a.apk", "file:///data/data/$me/files/passwords.enc", "javascript:alert(1)", "data:text/html,x"))
            assertNull(u, Borders.outgoing(Intent(Intent.ACTION_VIEW, Uri.parse(u)), me))
        assertNull(Borders.outgoing(parse("intent://x#Intent;scheme=https;package=$me;end"), me))
        assertNull(Borders.outgoing(parse("intent:content://$me.updates/a#Intent;launchFlags=0x1;end"), me))
    }

    @Test fun uploadsAreOnlyEverYourFiles() {
        val photo = Uri.parse("content://media/external/images/1")
        fun picked(vararg s: String) = Borders.picked(s.map(Uri::parse).toTypedArray(), me)?.toList()
        assertEquals(listOf(photo), picked("content://media/external/images/1", "content://$me.updates/updates/x", "content://0@$me.updates/updates/x"))
        assertNull(picked("file:///data/user/0/$me/files/passwords.enc"))
        assertNull(picked("file:///sdcard/DCIM/1.jpg"))
        assertNull(Borders.picked(null, me))
    }
}
