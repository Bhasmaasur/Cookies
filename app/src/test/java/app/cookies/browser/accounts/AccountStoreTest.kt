package app.cookies.browser.accounts

import app.cookies.browser.data.AccountStore
import app.cookies.browser.data.Backup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Accounts are kept, reloaded, offered in the right order, and carried in a backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun keptAndReloaded() {
        val f = File(tmp.root, "accounts.json")
        val s = AccountStore(f)
        val g = s.add(AccountProvider.GOOGLE, " Sam@Gmail.com ", "Sam Lee")
        val p = s.add(AccountProvider.PROTON, "sam@proton.me")
        assertEquals("the first one is the main one", g.id, s.main?.id)
        s.setMain(p.id)
        s.markSignedIn(g.id, true)
        s.decline("other@gmail.com")
        val again = AccountStore(f)
        assertEquals(2, again.items.size)
        assertEquals("sam@gmail.com", again.get(g.id)?.email)
        assertEquals("SL", again.get(g.id)?.initials)
        assertTrue(again.get(g.id)!!.signedIn)
        assertEquals(p.id, again.main?.id)
        assertTrue(again.isDeclined("Other@gmail.com"))
    }

    @Test fun addingTwiceUpdates() {
        val s = AccountStore(File(tmp.root, "a.json"))
        val a = s.add(AccountProvider.GOOGLE, "sam@gmail.com")
        val b = s.add(AccountProvider.GOOGLE, "SAM@gmail.com", "Sam")
        assertEquals(a.id, b.id)
        assertEquals(1, s.items.size)
        assertEquals("Sam", s.items[0].name)
    }

    @Test fun theSitesOwnServiceIsOfferedFirst() {
        val s = AccountStore(File(tmp.root, "b.json"))
        s.add(AccountProvider.GOOGLE, "sam@gmail.com")
        s.add(AccountProvider.MICROSOFT, "sam@outlook.com")
        s.add(AccountProvider.OTHER, "sam@company.example")
        assertEquals("sam@outlook.com", s.emailsFor("login.live.com").first().email)
        assertEquals("the main account first elsewhere", "sam@gmail.com", s.emailsFor("shop.example").first().email)
        assertEquals(3, s.emailsFor("shop.example").size)
    }

    @Test fun removingAndSigningOut() {
        val s = AccountStore(File(tmp.root, "c.json"))
        val a = s.add(AccountProvider.GOOGLE, "a@gmail.com", signedIn = true)
        val b = s.add(AccountProvider.GOOGLE, "b@gmail.com", signedIn = true)
        val m = s.add(AccountProvider.MICROSOFT, "c@outlook.com", signedIn = true)
        s.markAllSignedOut(AccountProvider.GOOGLE)
        assertFalse(s.get(a.id)!!.signedIn); assertFalse(s.get(b.id)!!.signedIn); assertTrue(s.get(m.id)!!.signedIn)
        s.markAllSignedOut()
        assertFalse(s.get(m.id)!!.signedIn)
        s.remove(a.id)
        assertNull(s.get(a.id))
        assertEquals("the main one moves on", b.id, s.main?.id)
    }

    @Test fun backupsCarryTheAddressesOnly() {
        val s = AccountStore(File(tmp.root, "d.json"))
        s.add(AccountProvider.GOOGLE, "sam@gmail.com", "Sam", signedIn = true)
        s.add(AccountProvider.OTHER, "sam@company.example", webmail = "https://mail.company.example/")
        val text = Backup.build(app.cookies.browser.CookiesApp.instance.settings, emptyList(), null, "test", accounts = s.exportJson())
        assertFalse("no sign-in state in a backup", text.contains("signedIn"))
        val parsed = Backup.parse(text)
        assertTrue(parsed.summary.contains("2 accounts"))
        val fresh = AccountStore(File(tmp.root, "e.json"))
        assertEquals(2, fresh.importJson(parsed.accounts!!))
        assertEquals("nothing twice", 0, fresh.importJson(parsed.accounts!!))
        assertFalse(fresh.items.any { it.signedIn })
        assertEquals("https://mail.company.example/", fresh.find(AccountProvider.OTHER, "sam@company.example")?.inbox)
    }
}
