package app.cookies.browser.data

import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.browser.WebViewFactory
import androidx.webkit.UserAgentMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** The built-in password manager's storage: encryption, matching, saving rules, import and export. */
class PasswordStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Like the Keystore box, with a key held in memory. */
    private class TestBox(val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()) : SealedBox {
        override fun seal(plain: ByteArray) = AesGcm.seal(key, plain)
        override fun open(sealed: ByteArray) = AesGcm.open(key, sealed)
    }

    private var clock = 1_000_000L
    private fun store(file: File = File(tmp.root, PasswordStore.FILE), box: SealedBox = TestBox()) =
        PasswordStore(file, box, CoroutineScope(Dispatchers.Unconfined), { clock }, Dispatchers.Unconfined).also { it.loadNow() }

    @Test fun savesEncryptedAndReadsBack() {
        val box = TestBox()
        val file = File(tmp.root, "p.enc")
        val s = store(file, box)
        s.save("https://Accounts.Example.com/signin?x=1", "ana@example.com", "correct horse battery staple")
        s.addNever("https://nope.example.org/login")
        assertTrue(file.exists())
        val bytes = file.readBytes()
        assertEquals("CPW1", String(bytes, 0, 4))
        val text = String(bytes, Charsets.ISO_8859_1)
        assertFalse("password in the clear", text.contains("battery"))
        assertFalse("username in the clear", text.contains("ana@example.com"))

        val again = store(file, box)
        assertEquals(1, again.count)
        val l = again.logins.single()
        assertEquals("https://accounts.example.com", l.origin)
        assertEquals("ana@example.com", l.username)
        assertEquals("correct horse battery staple", l.password)
        assertTrue(again.isNever("https://nope.example.org"))
    }

    @Test fun aFileThatCantBeOpenedIsNeverOverwritten() {
        val file = File(tmp.root, "p.enc")
        store(file, TestBox()).save("https://example.com", "a", "secret-1")
        val before = file.readBytes()
        // The Keystore key is gone (a phone reset): another key can't open the file.
        val s = store(file, TestBox())
        assertTrue(s.unreadable)
        assertNull(s.save("https://example.com", "b", "secret-2"))
        assertTrue(before.contentEquals(file.readBytes()))
        s.startOver()
        assertFalse(s.unreadable)
        assertTrue(File(tmp.root, "p.enc.unreadable").exists())
        assertNotNull(s.save("https://example.com", "b", "secret-2"))
        assertEquals(1, s.count)
    }

    @Test fun offersThisSitesPasswordsExactOnesFirst() {
        val s = store()
        s.save("https://accounts.example.com", "ana", "p1")
        clock += 10
        s.save("https://www.example.com", "ben", "p2")
        s.save("https://example.org", "cy", "p3")
        s.save("http://insecure.example.com", "dee", "p4")

        val m = s.matches("https://www.example.com/login")
        // This page's own first, then the rest of the site, most recently used first.
        assertEquals(listOf("ben", "dee", "ana"), m.map { it.login.username })
        assertTrue(m[0].exact)
        assertFalse(m[1].exact)
        // A password saved on a secure page is never offered to a page that isn't secure.
        assertEquals(listOf("dee"), s.matches("http://insecure.example.com/").map { it.login.username })
        assertTrue(s.matches("http://www.example.com/").none { it.login.username == "ben" })
        // Nothing for look-alikes or other sites.
        assertTrue(s.matches("https://example.com.evil.net/").isEmpty())
        assertTrue(s.matches("https://examp1e.com/").isEmpty())
        assertTrue(s.matches("javascript:alert(1)").isEmpty())
    }

    @Test fun savingTheSameAccountUpdatesIt() {
        val s = store()
        assertEquals(PasswordStore.Outcome.NEW, s.outcome("https://example.com", "ana", "one"))
        val first = s.save("https://example.com", "ana", "one")!!
        assertEquals(PasswordStore.Outcome.SAME, s.outcome("https://example.com/other", "ana", "one"))
        assertEquals(PasswordStore.Outcome.UPDATE, s.outcome("https://example.com", "ana", "two"))
        s.save("https://example.com", "ana", "two")
        assertEquals(1, s.count)
        assertEquals(first.id, s.logins.single().id)
        assertEquals("two", s.logins.single().password)
        assertNull("empty passwords aren't saved", s.save("https://example.com", "ben", ""))
    }

    @Test fun savingOnASiteTakesItOffTheNeverList() {
        val s = store()
        s.addNever("https://example.com")
        assertTrue(s.isNever("https://example.com/login"))
        s.save("https://example.com", "ana", "pw")
        assertFalse(s.isNever("https://example.com"))
    }

    @Test fun editRefusesDuplicatesAndEmptyPasswords() {
        val s = store()
        val a = s.save("https://example.com", "ana", "1")!!
        s.save("https://example.com", "ben", "2")
        assertFalse(s.edit(a.id, "ben", "3"))
        assertFalse(s.edit(a.id, "ana", ""))
        assertTrue(s.edit(a.id, "ana2", "4"))
        assertEquals("4", s.find("https://example.com", "ana2")!!.password)
        s.markUsed(a.id)
        assertEquals(1, s.find("https://example.com", "ana2")!!.timesUsed)
        s.delete(a.id)
        assertEquals(1, s.count)
    }

    @Test fun importsChromeFirefoxBitwardenAndOnePasswordExports() {
        val s = store()
        val chrome = "name,url,username,password,note\n" +
            "example.com,https://example.com/login,ana@example.com,\"pa,ss\"\"word\",\n" +
            "app,android://abc@com.example.app/,x,y,\n" +
            "nopass,https://empty.example.com/,u,,\n"
        assertEquals(PasswordStore.ImportResult(1, 0, 2), s.importCsv(chrome))
        assertEquals("pa,ss\"word", s.find("https://example.com", "ana@example.com")!!.password)

        val firefox = "\"url\",\"username\",\"password\",\"httpRealm\",\"formActionOrigin\",\"guid\",\"timeCreated\",\"timeLastUsed\",\"timePasswordChanged\"\r\n" +
            "\"https://example.com\",\"ana@example.com\",\"new-one\",,\"https://example.com\",\"{1}\",\"1\",\"1\",\"1\"\r\n" +
            "\"https://router.home:8443\",\"admin\",\"r\",\"Router\",,\"{2}\",\"1\",\"1\",\"1\"\r\n" +
            "\"chrome://FirefoxAccounts\",\"me\",\"x\",\"Firefox Accounts credentials\",,\"{3}\",\"1\",\"1\",\"1\"\r\n"
        assertEquals(PasswordStore.ImportResult(1, 1, 1), s.importCsv(firefox))
        assertEquals("new-one", s.find("https://example.com", "ana@example.com")!!.password)
        assertNotNull(s.find("https://router.home:8443", "admin"))

        val bitwarden = "\uFEFFfolder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n" +
            ",,login,GitHub,,,0,https://github.com/login,octo,gh-pass,\n" +
            ",,note,Secret note,\"line 1\nline 2\",,0,,,,\n"
        assertEquals(PasswordStore.ImportResult(1, 0, 1), s.importCsv(bitwarden))
        assertEquals("gh-pass", s.find("https://github.com", "octo")!!.password)

        val onePassword = "Title,Url,Username,Password,OTPAuth,Favorite,Archived,Tags,Notes\n" +
            "Shop,https://shop.example.net,buyer,1p-pass,,false,false,,\n"
        assertEquals(PasswordStore.ImportResult(1, 0, 0), s.importCsv(onePassword))
        assertEquals(4, s.count)
    }

    @Test(expected = IllegalArgumentException::class)
    fun notAPasswordFile() { store().importCsv("title,author\nA,B\n") }

    @Test fun exportsInChromesFormatAndImportsBack() {
        val s = store()
        s.save("https://example.com", "ana", "with,comma \"and quotes\"\nand a line")
        s.save("https://router.home:8443", "", "admin")
        val csv = s.exportCsv()
        assertTrue(csv.startsWith("name,url,username,password,note\n"))
        val other = store(File(tmp.root, "other.enc"))
        assertEquals(PasswordStore.ImportResult(2, 0, 0), other.importCsv(csv))
        assertEquals("with,comma \"and quotes\"\nand a line", other.find("https://example.com", "ana")!!.password)
        assertEquals("admin", other.find("https://router.home:8443", "")!!.password)
    }

    @Test fun normalizesOrigins() {
        assertEquals("https://example.com", PasswordStore.normalizeOrigin("HTTPS://Example.COM:443/path?q#h"))
        assertEquals("http://example.com", PasswordStore.normalizeOrigin("http://example.com:80"))
        assertEquals("https://example.com:8443", PasswordStore.normalizeOrigin("https://example.com:8443/x"))
        assertEquals("https://example.com", PasswordStore.normalizeOrigin("https://user:pw@example.com/"))
        assertNull(PasswordStore.normalizeOrigin("android://abc@com.example/"))
        assertNull(PasswordStore.normalizeOrigin("javascript:alert(1)"))
        assertNull(PasswordStore.normalizeOrigin(""))
    }

    @Test fun generatesStrongPasswords() {
        val seen = HashSet<String>()
        repeat(500) {
            val p = PasswordStore.generate()
            assertEquals(15, p.length)
            assertTrue(p, p.any { it.isLowerCase() } && p.any { it.isUpperCase() } && p.any { it.isDigit() } && p.any { it in "-_.:!" })
            assertTrue("look-alike in $p", p.none { it in "lI1O0" })
            seen.add(p)
        }
        assertEquals(500, seen.size)
        assertEquals(10, PasswordStore.generate(10).length)
        assertEquals(15, PasswordStore.generate(4).length) // a silly limit is ignored
        assertEquals(15, PasswordStore.generate(64).length)
    }

    @Test fun recognizesSignInAddresses() {
        val signIn = listOf(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=1&redirect_uri=x",
            "https://accounts.google.com/v3/signin/identifier",
            "https://appleid.apple.com/auth/authorize?client_id=x",
            "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
            "https://www.facebook.com/v19.0/dialog/oauth?client_id=1&redirect_uri=x",
            "https://github.com/login/oauth/authorize?client_id=1",
            "https://example.okta.com/oauth2/v1/authorize?client_id=1",
            "https://shop.example.com/oauth/authorize?client_id=1&response_type=code",
            "https://idp.example.edu/idp/profile/SAML2/Redirect/SSO?SAMLRequest=abc",
            "https://example-app.firebaseapp.com/__/auth/handler?apiKey=x&authType=signInViaPopup",
        )
        for (u in signIn) assertTrue(u, UrlUtils.isSignInUrl(u))
        val not = listOf(
            "https://www.google.com/search?q=sign+in",
            "https://news.example.com/article/how-to-log-in",
            "https://ads.example.net/click?redirect=https://shop.example.com",
            "https://www.facebook.com/somepage",
        )
        for (u in not) assertFalse(u, UrlUtils.isSignInUrl(u))
    }

    @Test fun clientHintsDontSayWebView() {
        fun meta(vararg b: Pair<String, String>) = UserAgentMetadata.Builder()
            .setBrandVersionList(b.map { (brand, v) -> UserAgentMetadata.BrandVersion.Builder().setBrand(brand).setMajorVersion(v).setFullVersion("$v.0.0.0").build() })
            .setPlatform("Android").setMobile(true).build()
        val brands = WebViewFactory.browserBrands(meta("Not)A;Brand" to "99", "Android WebView" to "131", "Chromium" to "131"))
            .brandVersionList.map { it.brand to it.majorVersion }
        assertEquals(listOf("Not)A;Brand" to "99", "Chromium" to "131"), brands)
        val onlyWebView = WebViewFactory.browserBrands(meta("Not)A;Brand" to "8", "Android WebView" to "131"))
            .brandVersionList.map { it.brand to it.majorVersion }
        assertEquals(listOf("Not)A;Brand" to "8", "Chromium" to "131"), onlyWebView)
        val chrome = meta("Google Chrome" to "131", "Chromium" to "131")
        assertTrue(WebViewFactory.browserBrands(chrome) === chrome)
    }
}
