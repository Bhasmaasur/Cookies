package app.cookies.browser.shields

import app.cookies.browser.security.HomeNet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** With the lists as they're in the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LinkGuardTest {
    private val links by lazy { LinkGuard.open(RuntimeEnvironment.getApplication()) }

    @Test fun codesThatSayWhoYouAreGo() {
        fun check(from: String, to: String) = assertEquals(to, links.clean(from))
        check("https://shop.example/p?id=7&fbclid=IwAR0x", "https://shop.example/p?id=7")
        check("https://shop.example/p?fbclid=IwAR0x", "https://shop.example/p")
        check("https://shop.example/p?gclid=1&color=red&msclkid=2#size", "https://shop.example/p?color=red#size")
        check("https://www.instagram.com/reel/abc/?igsh=MXg%3D", "https://www.instagram.com/reel/abc/")
        check("https://youtu.be/abc?si=XyZ&t=42", "https://youtu.be/abc?t=42")
        check("https://x.com/nasa/status/1?s=20&t=abc", "https://x.com/nasa/status/1")
        // Not codes, or not there.
        for (same in listOf("https://shop.example/p?id=7", "https://shop.example/p", "https://shop.example/?q=fbclid", "https://shop.example/p#a?fbclid=1",
            "https://shop.example/watch?si=1&t=3", "https://shop.example/p?utm_source=news", "https://shop.example/p?a&b=&c=%20%2B", "about:blank", ""))
            check(same, same)
    }

    @Test fun trackersOnTheWayAreSkipped() {
        assertEquals("https://shop.example/a?b=1", links.skip("https://www.googleadservices.com/pagead/aclk?sa=L&adurl=https%3A%2F%2Fshop.example%2Fa%3Fb%3D1"))
        assertEquals("https://news.example/story", links.skip("https://www.google.com/amp/s/news.example/story"))
        assertEquals("https://news.example/story", links.skip("https://news-example.cdn.ampproject.org/c/s/news.example/story"))
        assertEquals("https://shop.example/x", links.skip("https://click.redditmail.com/CL0/https:%2F%2Fshop.example%2Fx/1/abc/def"))
        // Nowhere to go, somewhere that isn't a web page, a name and password in the address, or the same site.
        for (stays in listOf("https://www.googleadservices.com/pagead/aclk?sa=L", "https://www.googleadservices.com/pagead/aclk?adurl=javascript:alert(1)",
            "https://www.googleadservices.com/pagead/aclk?adurl=intent%3A%2F%2Fx", "https://www.googleadservices.com/pagead/aclk?adurl=https%3A%2F%2Fbank.example%40evil.example%2F",
            "https://www.google.com/amp/s/www.google.com/x", "https://shop.example/?adurl=https%3A%2F%2Fother.example", ""))
            assertNull(stays, links.skip(stays))
    }

    @Test fun onlyOnTheWayToAnotherSite() {
        val u = "https://www.shop.example/p?id=7&gclid=1"
        assertEquals("https://www.shop.example/p?id=7", links.instead(u, "news.example"))
        assertEquals("typed, or from another app", "https://www.shop.example/p?id=7", links.instead(u, ""))
        assertEquals("inside the site it's the site's own", u, links.instead(u, "m.shop.example"))
        val signIn = "https://accounts.google.com/o/oauth2/v2/auth?client_id=1&redirect_uri=x&_gl=1"
        assertEquals("signing in is left alone", signIn, links.instead(signIn, "shop.example"))
        assertEquals("both at once", "https://shop.example/a", links.instead("https://www.googleadservices.com/pagead/aclk?adurl=https%3A%2F%2Fshop.example%2Fa%3Fgclid%3D9", "www.google.com"))
    }

    @Test fun theNetworkAtHomeIsClosedToWebsites() {
        for (h in listOf("localhost", "app.localhost", "127.0.0.1", "127.1.2.3", "0.0.0.0", "10.0.0.1", "192.168.1.1", "172.16.0.1", "172.31.255.1", "169.254.169.254", "[::1]", "::1",
            "[fd00::1]", "[fe80::1]", "[::ffff:127.0.0.1]", "router.lan", "printer.local", "LOCALHOST", "100.64.0.1")) assertTrue(h, HomeNet.isHome(h))
        for (h in listOf("example.com", "8.8.8.8", "172.15.0.1", "172.32.0.1", "192.169.1.1", "11.0.0.1", "local.example.com", "localhost.example.com", "[2606:4700::1111]", "")) assertFalse(h, HomeNet.isHome(h))
        assertFalse(HomeNet.allows("news.example", "192.168.1.1"))
        assertTrue("a page at home may", HomeNet.allows("192.168.1.1", "192.168.1.20"))
        assertTrue(HomeNet.allows("news.example", "cdn.example"))
        val trusted = HomeNet.trusted(RuntimeEnvironment.getApplication().assets.open("filters/brave-localhost.txt").bufferedReader().readText())
        assertTrue("a hardware wallet's own site", HomeNet.allows("connect.trezor.io", "127.0.0.1", trusted))
        assertFalse(HomeNet.allows("nottrezor.io", "127.0.0.1", trusted))
    }

    @Test fun placesWherePicturesStayExact() {
        val places = ShieldsManager.exactPlaces(RuntimeEnvironment.getApplication().assets.open("filters/brave-webcompat.json").bufferedReader().readText())
        assertTrue(places.toString(), "google.com/maps/" in places && "meet.google.com/" in places)
        assertFalse("google.com/" in places)
    }
}
