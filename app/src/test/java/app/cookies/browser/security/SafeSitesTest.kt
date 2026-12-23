package app.cookies.browser.security

import app.cookies.browser.browser.SearchSuggest
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.browser.WebViewFactory
import app.cookies.browser.downloads.SiteEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Whose address is whose: banks, their fake copies, and what belongs together. */
class SafeSitesTest {
    @Test fun everyIndianBankIsASiteOfItsOwn() {
        assertEquals("sbi.bank.in", UrlUtils.site("sbi.bank.in"))
        assertEquals("hdfc.bank.in", UrlUtils.site("netbanking.hdfc.bank.in"))
        assertFalse("one bank's password must not be offered at another", UrlUtils.sameSite("sbi.bank.in", "hdfc.bank.in"))
        assertTrue(UrlUtils.sameSite("www.hdfc.bank.in", "netbanking.hdfc.bank.in"))
        assertEquals("x.fin.in", UrlUtils.site("www.x.fin.in"))
        // The rest is as it was.
        assertEquals("example.co.uk", UrlUtils.site("www.example.co.uk"))
        assertEquals("google.com", UrlUtils.site("accounts.google.com"))
        assertEquals("someone.github.io", UrlUtils.site("someone.github.io"))
        assertEquals("bank.in", UrlUtils.site("bank.in"))
        assertEquals("localhost", UrlUtils.site("localhost"))
        assertEquals("192.168.1.1", UrlUtils.site("192.168.1.1"))
        val store = app.cookies.browser.data.PasswordStore(File.createTempFile("passwords", ".x").apply { delete() }, object : app.cookies.browser.data.SealedBox {
            override fun seal(plain: ByteArray) = plain
            override fun open(sealed: ByteArray) = sealed
        }, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        store.save("https://retail.sbi.bank.in", "me", "secret")
        assertEquals(1, store.matches("https://www.sbi.bank.in").size)
        assertTrue(store.matches("https://www.hdfc.bank.in").isEmpty())
    }

    @Test fun fakeCopiesAreFoundOut() {
        val fakes = mapOf(
            "paypal.com.login.verify-account.example" to "PayPal", // a real address in front
            "www.paypal.com-signin.top" to "PayPal", "secure-account-paypal.com-service.walkin.com" to "PayPal", "www-hdfcbank-com.evil.ru" to "HDFC Bank",
            "paypa1.com" to "PayPal", "pаypal.com" to "PayPal", "xn--pypal-4ve.com" to "PayPal", // a digit; a Cyrillic а
            "lcicibank.com" to "ICICI Bank", "wel1sfargo.com" to "Wells Fargo", "arnericanexpress.com" to "American Express",
            "hdfcbnak.com" to "HDFC Bank", "coinbasse.com" to "Coinbase", "wellsfarg0.com" to "Wells Fargo", // a slip of the finger
            "hdfcbank-kyc-update.com" to "HDFC Bank", "netbanking-icicibank.info" to "ICICI Bank", "paypal-login.web.app" to "PayPal",
            "hdfcbank.weebly.com" to "HDFC Bank", "axisbank.xyz" to "Axis Bank", "protect-coinbase.com" to "Coinbase", "help-paypal.de" to "PayPal",
            "coinbase.secure-login.example" to "Coinbase",
        )
        for ((host, who) in fakes) assertEquals(host, who, SafeSites.lookalike(host)?.real)
        assertEquals("the way to the real one", "hdfc.bank.in", SafeSites.lookalike("hdfcbank-kyc.top")!!.realDomain)
    }

    @Test fun realSitesAreLeftAlone() {
        for (host in listOf(
            "www.paypal.com", "paypal.me", "netbanking.hdfcbank.com", "www.hdfc.bank.in", "sbi.bank.in", "retail.onlinesbi.sbi", "hsbc.com.br", "citibank.com.sg", "www.hsbc.fr",
            "paypal.com.tr", "deutschebank.co.in", "www-paypal-com.translate.goog", "google.com", "chatgpt.com", "claude.ai", "finance.yahoo.com", "revolt.tv",
            "foodbank.org", "discovery.com", "stripes.com", "purchase.edu", "chaseoaks.org", "mywise.org", "kingkraken.net", "visaguide.world", "wellness.com",
            "incometax.gov.in", "tax.service.gov.uk", "usa.gov", "barclay.com", "combank.lk", "192.168.0.1", "localhost", "crypto.news", "onlinesbm.com",
        )) assertNull(host, SafeSites.lookalike(host)?.real)
    }

    @Test fun aCopyOfASiteYouHaveAPasswordFor() {
        val mine = listOf("www.mybank-example.com", "forum.example.org")
        assertEquals("mybank-example.com", SafeSites.looksLikeOneOf("rnybank-example.com", mine))
        assertNull("itself", SafeSites.looksLikeOneOf("login.mybank-example.com", mine))
        assertNull(SafeSites.looksLikeOneOf("somethingelse.com", mine))
    }

    @Test fun whichSitesAreProtected() {
        for (h in listOf("www.paypal.com", "netbanking.hdfcbank.com", "abc.bank.in", "www.vietcombank.com.vn", "ebanking.somewhere.ch", "bankofireland.com", "incometax.gov.in", "vault.bitwarden.com", "hsbc.fr"))
            assertTrue(h, SafeSites.isImportant(h))
        for (h in listOf("news.example.com", "foodbank.org", "databank.com", "google.com", "reddit.com", "embankment.org", "chatgpt.com", ""))
            assertFalse(h, SafeSites.isImportant(h))
        // Said to be genuine only when that's certain, never by the look of the name.
        assertNotNull(SafeSites.certainly("www.paypal.com"))
        assertNotNull(SafeSites.certainly("anything.bank.in"))
        assertNull(SafeSites.certainly("secure-ebanking-login.example"))
        assertTrue("protected all the same", SafeSites.isImportant("secure-ebanking-login.example"))
    }

    @Test fun incompleteOrUnsortedProtectionCachesAreIgnored() {
        val file = File.createTempFile("protection", ".bin")
        try {
            ThreatList(longArrayOf(4L, 2L)).save(file, 7L)
            assertNull(ThreatList.load(file, 7L))
            ThreatList(longArrayOf(2L, 4L)).save(file, 7L)
            java.io.RandomAccessFile(file, "rw").use { it.setLength(file.length() - 1) }
            assertNull(ThreatList.load(file, 7L))
        } finally { file.delete() }
    }

    @Test fun theListOfScamSites() {
        val asset = listOf(File("src/main/assets/filters/threats.txt"), File("app/src/main/assets/filters/threats.txt")).first { it.exists() }
        val list = ThreatList.parse(asset.bufferedReader())
        assertTrue("${list.size}", list.size > 100_000)
        val one = asset.useLines { l -> l.first { it.startsWith("||") } }.removePrefix("||").removeSuffix("^")
        assertTrue(list.contains(one)); assertTrue(list.contains("www.$one"))
        assertEquals("no real bank on it", emptyList<String>(), SafeSites.KNOWN.flatMap { it.domains }.filter { list.contains(it) })
        for (h in listOf("google.com", "wikipedia.org", "example.com", "amazon.in", "com")) assertFalse(h, list.contains(h))
        // Saved and read back; not when the list it came from has changed.
        val f = File.createTempFile("threats", ".bin")
        list.save(f, 7L)
        assertEquals(list.size, ThreatList.load(f, 7L)!!.size)
        assertTrue(ThreatList.load(f, 7L)!!.contains(one))
        assertNull(ThreatList.load(f, 8L))
        f.delete()
    }

    @Test fun closingABankSignsOutButTheBankStillKnowsThePhone() {
        val gone = WebViewFactory.ofSession(listOf(
            "JSESSIONID=abc; path=/netbanking; secure; httponly", "auth=1; domain=.bank.example; path=/", "device=9; expires=Fri, 01 Jan 2027 00:00:00 GMT; path=/", "keep=1; max-age=99",
        ))
        assertEquals(2, gone.size)
        assertTrue(gone[0].startsWith("JSESSIONID=; Max-Age=0;") && "Path=/netbanking" in gone[0] && "Domain" !in gone[0])
        assertTrue(gone[1].startsWith("auth=; ") && gone[1].endsWith("Domain=.bank.example"))
        val own = WebViewFactory.ofSession(listOf("sid=1; domain=www.bank.example; path=/"))
        assertEquals(listOf(true, false), own.map { "Domain" !in it })
    }

    @Test fun numbersAddressesAndPasswordsAreNotSentAsYouType() {
        for (t in listOf("4111 1111 1111 1111", "call 9876543210", "me@example.com", "my mail me@example.com", "Tr0ub4dor&3!", "hunter2!x9"))
            assertFalse(t, SearchSuggest.worthAsking(t))
        for (t in listOf("weather tomorrow", "iphone 17", "covid-19", "c++ tutorial", "5g", "what's new 2026", "windows11")) assertTrue(t, SearchSuggest.worthAsking(t))
    }

    @Test fun cookiesForVideoPagesOnlyTravelEncrypted() {
        assertTrue(SiteEngine.netscapeCookies("www.video.example", "a=1", 99).contains(".video.example\tTRUE\t/\tTRUE\t99\ta\t1"))
        assertTrue(SiteEngine.netscapeCookies("www.video.example", "a=1", 99, secure = false).contains("\tFALSE\t99"))
    }
}
