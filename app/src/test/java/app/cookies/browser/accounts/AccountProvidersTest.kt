package app.cookies.browser.accounts

import app.cookies.browser.accounts.AccountProvider.APPLE
import app.cookies.browser.accounts.AccountProvider.GOOGLE
import app.cookies.browser.accounts.AccountProvider.MICROSOFT
import app.cookies.browser.accounts.AccountProvider.OTHER
import app.cookies.browser.accounts.AccountProvider.PROTON
import app.cookies.browser.accounts.AccountProvider.TUTA
import app.cookies.browser.accounts.AccountProvider.YAHOO
import app.cookies.browser.accounts.AccountProvider.ZOHO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Which service an address or a page belongs to, and which pages are sign-in pages. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountProvidersTest {
    @Test fun addressesFindTheirService() {
        mapOf(
            "sam@gmail.com" to GOOGLE, "Sam@GoogleMail.com" to GOOGLE,
            "sam@outlook.com" to MICROSOFT, "sam@hotmail.co.uk" to MICROSOFT, "sam@live.fr" to MICROSOFT, "sam@msn.com" to MICROSOFT,
            "sam@icloud.com" to APPLE, "sam@me.com" to APPLE,
            "sam@proton.me" to PROTON, "sam@pm.me" to PROTON, "sam@protonmail.ch" to PROTON,
            "sam@tuta.com" to TUTA, "sam@tutanota.de" to TUTA, "sam@keemail.me" to TUTA,
            "sam@zohomail.in" to ZOHO, "sam@zoho.eu" to ZOHO,
            "sam@yahoo.com" to YAHOO, "sam@yahoo.co.in" to YAHOO, "sam@ymail.com" to YAHOO,
            "sam@company.example" to OTHER, "sam@gmx.de" to OTHER, "sam@fastmail.com" to OTHER,
            // Look-alikes aren't the service's.
            "sam@notgmail.com" to OTHER, "sam@gmail.com.evil.example" to OTHER, "sam@myoutlook.com" to OTHER,
        ).forEach { (email, p) -> assertEquals(email, p, AccountProvider.forEmail(email)) }
    }

    @Test fun signInPagesAreToldFromTheRest() {
        assertTrue(GOOGLE.isSignInPage("https://accounts.google.com/v3/signin/identifier?continue=x"))
        assertTrue(GOOGLE.isSignInPage("https://accounts.google.com/signin/oauth/id?client_id=1"))
        assertFalse(GOOGLE.isSignInPage("https://myaccount.google.com/"))
        assertFalse(GOOGLE.isSignInPage("https://mail.google.com/mail/u/0/"))
        assertTrue(MICROSOFT.isSignInPage("https://login.live.com/login.srf"))
        assertTrue(MICROSOFT.isSignInPage("https://login.microsoftonline.com/common/oauth2/v2.0/authorize"))
        assertFalse(MICROSOFT.isSignInPage("https://account.microsoft.com/"))
        assertTrue(APPLE.isSignInPage("https://account.apple.com/sign-in"))
        assertTrue(APPLE.isSignInPage("https://appleid.apple.com/auth/authorize?client_id=x"))
        assertFalse(APPLE.isSignInPage("https://account.apple.com/account/manage"))
        assertTrue(PROTON.isSignInPage("https://account.proton.me/login"))
        assertTrue(PROTON.isSignInPage("https://account.proton.me/mail"))
        assertFalse("only a hub", PROTON.isSignInPage("https://account.proton.me/"))
        assertFalse(PROTON.isSignInPage("https://account.proton.me/u/0/mail/account-password"))
        assertFalse(PROTON.isSignInPage("https://mail.proton.me/u/0/inbox"))
        assertTrue(TUTA.isSignInPage("https://app.tuta.com/login"))
        assertFalse(TUTA.isSignInPage("https://app.tuta.com/mail/abc"))
        assertTrue(ZOHO.isSignInPage("https://accounts.zoho.com/signin?servicename=VirtualOffice"))
        assertFalse(ZOHO.isSignInPage("https://accounts.zoho.com/home"))
        assertTrue(YAHOO.isSignInPage("https://login.yahoo.com/?done=x"))
        assertFalse(YAHOO.isSignInPage("https://login.yahoo.com/account/personalinfo"))
        assertNull(AccountProvider.signInPageOf("https://www.example.com/login"))
        assertEquals(GOOGLE, AccountProvider.signInPageOf("https://accounts.google.com/ServiceLogin"))
    }

    @Test fun sitesBelongToTheirService() {
        assertEquals(GOOGLE, AccountProvider.ofHost("myaccount.google.com"))
        assertEquals(MICROSOFT, AccountProvider.ofHost("outlook.live.com"))
        assertEquals(APPLE, AccountProvider.ofHost("www.icloud.com"))
        assertNull(AccountProvider.ofHost("google.com.evil.example"))
        assertNull(AccountProvider.ofHost("shop.example"))
    }

    @Test fun whatWasTypedBecomesAnAddress() {
        assertEquals("sam@gmail.com", GOOGLE.emailFrom(" Sam@Gmail.com "))
        assertEquals("sam@gmail.com", GOOGLE.emailFrom("sam"))
        assertEquals("eric.norbert@proton.me", PROTON.emailFrom("eric.norbert"))
        assertEquals("sam@yahoo.com", YAHOO.emailFrom("sam"))
        assertNull("a phone number", MICROSOFT.emailFrom("+44 7700 900000"))
        assertNull("a phone number", GOOGLE.emailFrom("+447700900000"))
        assertNull("no default domain", APPLE.emailFrom("sam"))
        assertNull(GOOGLE.emailFrom("not an address@"))
    }

    @Test fun webmailOfOtherServices() {
        assertEquals("https://www.gmx.net/", AccountProvider.webmailFor("sam@gmx.de"))
        assertEquals("https://app.fastmail.com/", AccountProvider.webmailFor("sam@fastmail.com"))
        assertEquals("https://mail.google.com/mail/", AccountProvider.webmailFor("sam@gmail.com"))
        assertNull(AccountProvider.webmailFor("sam@company.example"))
    }

    @Test fun everyServiceHasItsPages() {
        AccountProvider.withSignIn.forEach { p ->
            assertTrue(p.name, p.signInUrl.startsWith("https://"))
            assertTrue(p.name, p.isSignInPage(p.signInUrl))
            assertTrue(p.name, p.inboxUrl!!.startsWith("https://"))
            assertTrue(p.name, p.manageUrl!!.startsWith("https://"))
            assertFalse("${p.name}: its account page isn't a sign-in page", p.isSignInPage(p.manageUrl!!))
        }
    }
}
