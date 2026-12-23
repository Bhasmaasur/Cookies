package app.cookies.browser

import app.cookies.browser.shields.FilterEngine
import app.cookies.browser.shields.FilterRequest
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.shields.ShieldsManager
import app.cookies.browser.shields.Verdict
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * "Sign in with Google / Apple / Microsoft / Facebook", email sign-ups and the captchas and payment
 * forms around them must work with Shields up: these are checked against every list the app loads,
 * assembled exactly as [ShieldsManager] does it.
 */
class SignInTest {

    companion object {
        lateinit var shields: FilterEngine

        @BeforeClass @JvmStatic
        fun load() {
            val e = FilterEngine()
            val (big, small) = (ShieldsManager.LISTS + ShieldsManager.ANNOYANCE_LISTS).partition {
                it.first.startsWith("hagezi-") || it.first == "peter-lowe.txt"
            }
            e.addLists(small.map { File("src/main/assets/filters/${it.first}").readText() } +
                File("src/main/assets/filters/cookies-extra.txt").readText())
            for ((name, _) in big) File("src/main/assets/filters/$name").bufferedReader().use { e.addDomainList(it) }
            e.freeze()
            shields = e
        }

        fun req(url: String, page: String, type: Int = ResourceType.infer(url, null)) =
            FilterRequest(url, url.toHttpUrl().host, page, type)
    }

    /** What a site loads to show its sign-in buttons and forms, and the pages they open. */
    private val signIn = listOf(
        // Google: the "Sign in with Google" button and One Tap, the older platform library, Firebase.
        "https://accounts.google.com/gsi/client" to ResourceType.SCRIPT,
        "https://accounts.google.com/gsi/style" to ResourceType.STYLESHEET,
        "https://accounts.google.com/gsi/button?theme=outline&size=large&client_id=123.apps.googleusercontent.com" to ResourceType.SUBDOCUMENT,
        "https://accounts.google.com/gsi/iframe/select?client_id=123.apps.googleusercontent.com" to ResourceType.SUBDOCUMENT,
        "https://accounts.google.com/gsi/status?client_id=123.apps.googleusercontent.com" to ResourceType.XHR,
        "https://apis.google.com/js/platform.js" to ResourceType.SCRIPT,
        "https://apis.google.com/js/api.js" to ResourceType.SCRIPT,
        "https://accounts.google.com/o/oauth2/v2/auth?client_id=1&redirect_uri=https%3A%2F%2Fshop.example.com%2Fcb&response_type=code&scope=email" to ResourceType.SUBDOCUMENT,
        "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=AIza" to ResourceType.XHR,
        "https://securetoken.googleapis.com/v1/token?key=AIza" to ResourceType.XHR,
        "https://www.gstatic.com/firebasejs/10.12.0/firebase-auth.js" to ResourceType.SCRIPT,
        "https://example-app.firebaseapp.com/__/auth/handler?apiKey=AIza" to ResourceType.SUBDOCUMENT,
        // Apple
        "https://appleid.cdn-apple.com/appleauth/static/jsapi/appleid/1/en_US/appleid.auth.js" to ResourceType.SCRIPT,
        "https://appleid.apple.com/auth/authorize?client_id=com.example&redirect_uri=https%3A%2F%2Fexample.com&response_type=code" to ResourceType.SUBDOCUMENT,
        // Microsoft
        "https://alcdn.msauth.net/browser/2.38.0/js/msal-browser.min.js" to ResourceType.SCRIPT,
        "https://login.microsoftonline.com/common/oauth2/v2.0/authorize?client_id=1&response_type=code" to ResourceType.SUBDOCUMENT,
        "https://login.live.com/oauth20_authorize.srf?client_id=1" to ResourceType.SUBDOCUMENT,
        // Facebook Login
        "https://connect.facebook.net/en_US/sdk.js" to ResourceType.SCRIPT,
        "https://connect.facebook.net/en_US/sdk.js#xfbml=1&version=v19.0" to ResourceType.SCRIPT,
        "https://www.facebook.com/v19.0/dialog/oauth?client_id=1&redirect_uri=https%3A%2F%2Fexample.com" to ResourceType.SUBDOCUMENT,
        "https://graph.facebook.com/v19.0/me?fields=name,email&access_token=x" to ResourceType.XHR,
        // GitHub, X, LinkedIn, Discord sign-in pages
        "https://github.com/login/oauth/authorize?client_id=1" to ResourceType.SUBDOCUMENT,
        "https://api.x.com/oauth/authenticate?oauth_token=abc" to ResourceType.SUBDOCUMENT,
        "https://www.linkedin.com/oauth/v2/authorization?response_type=code&client_id=1" to ResourceType.SUBDOCUMENT,
        "https://discord.com/oauth2/authorize?client_id=1&response_type=code" to ResourceType.SUBDOCUMENT,
        // Sign-in services sites use for their own accounts
        "https://cdn.auth0.com/js/auth0-spa-js/2.1/auth0-spa-js.production.js" to ResourceType.SCRIPT,
        "https://example.us.auth0.com/authorize?client_id=1&response_type=code" to ResourceType.SUBDOCUMENT,
        "https://global.oktacdn.com/okta-signin-widget/7.0.0/js/okta-sign-in.min.js" to ResourceType.SCRIPT,
        "https://clerk.example.com/npm/@clerk/clerk-js@5/dist/clerk.browser.js" to ResourceType.SCRIPT,
        "https://example.supabase.co/auth/v1/token?grant_type=password" to ResourceType.XHR,
        "https://cognito-idp.us-east-1.amazonaws.com/" to ResourceType.XHR,
        // Captchas on sign-up and sign-in forms
        "https://www.google.com/recaptcha/api.js" to ResourceType.SCRIPT,
        "https://www.google.com/recaptcha/enterprise.js?render=6Lc" to ResourceType.SCRIPT,
        "https://www.gstatic.com/recaptcha/releases/abc/recaptcha__en.js" to ResourceType.SCRIPT,
        "https://www.google.com/recaptcha/api2/anchor?ar=1&k=6Lc" to ResourceType.SUBDOCUMENT,
        "https://www.recaptcha.net/recaptcha/api.js" to ResourceType.SCRIPT,
        "https://js.hcaptcha.com/1/api.js" to ResourceType.SCRIPT,
        "https://newassets.hcaptcha.com/captcha/v1/abc/static/hcaptcha.html" to ResourceType.SUBDOCUMENT,
        "https://challenges.cloudflare.com/turnstile/v0/api.js" to ResourceType.SCRIPT,
        "https://client-api.arkoselabs.com/v2/api.js" to ResourceType.SCRIPT,
        // Payments at the end of a sign-up
        "https://js.stripe.com/v3/" to ResourceType.SCRIPT,
        "https://m.stripe.network/inner.html" to ResourceType.SUBDOCUMENT,
        "https://www.paypal.com/sdk/js?client-id=abc" to ResourceType.SCRIPT,
        "https://checkout.razorpay.com/v1/checkout.js" to ResourceType.SCRIPT,
        "https://pay.google.com/gp/p/js/pay.js" to ResourceType.SCRIPT,
    )

    @Test fun signInButtonsCaptchasAndPaymentsAreNotBlocked() {
        val blocked = signIn.filter { (url, type) -> shields.match(req(url, "shop.example.com", type)) == Verdict.BLOCK }
        assertTrue("blocked:\n" + blocked.joinToString("\n") { it.first }, blocked.isEmpty())
    }

    @Test fun chatGptAndClaudeGetEverythingTheirSignInNeeds() {
        val need = mapOf(
            "claude.ai" to listOf(
                "https://accounts.google.com/gsi/client" to ResourceType.SCRIPT,
                "https://challenges.cloudflare.com/turnstile/v0/api.js" to ResourceType.SCRIPT,
                "https://challenges.cloudflare.com/cdn-cgi/challenge-platform/h/g/turnstile/if/ov2/av0/rcv/x/0x4AAA/auto/normal/auto/" to ResourceType.SUBDOCUMENT,
                "https://claude.ai/cdn-cgi/challenge-platform/scripts/jsd/main.js" to ResourceType.SCRIPT,
                "https://claude.ai/cdn-cgi/challenge-platform/h/g/orchestrate/chl_page/v1?ray=1" to ResourceType.SCRIPT,
                "https://claude.ai/api/auth/verify_google" to ResourceType.XHR,
                "https://claude.ai/api/auth/send_magic_link" to ResourceType.XHR,
                "https://claude.ai/api/bootstrap" to ResourceType.XHR,
                "https://claude.ai/api/organizations/1/chat_conversations/2/completion" to ResourceType.XHR,
                "https://assets-proxy.anthropic.com/claude-ai/v2/assets/v1/index.js" to ResourceType.SCRIPT,
                "https://js.stripe.com/v3/" to ResourceType.SCRIPT,
            ),
            "chatgpt.com" to listOf(
                "https://chatgpt.com/api/auth/session" to ResourceType.XHR,
                "https://chatgpt.com/api/auth/signin/openai?prompt=login" to ResourceType.XHR,
                "https://chatgpt.com/backend-anon/sentinel/chat-requirements" to ResourceType.XHR,
                "https://chatgpt.com/backend-api/conversation" to ResourceType.XHR,
                "https://chatgpt.com/cdn-cgi/challenge-platform/scripts/jsd/main.js" to ResourceType.SCRIPT,
                "https://sentinel.openai.com/sentinel/sdk.js" to ResourceType.SCRIPT,
                "https://sentinel.openai.com/backend-api/sentinel/frame.html" to ResourceType.SUBDOCUMENT,
                "https://cdn.oaistatic.com/assets/root.js" to ResourceType.SCRIPT,
                "https://accounts.google.com/gsi/client" to ResourceType.SCRIPT,
                "https://files.oaiusercontent.com/file-1" to ResourceType.IMAGE,
            ),
            "auth.openai.com" to listOf(
                "https://auth-cdn.oaistatic.com/assets/route.js" to ResourceType.SCRIPT,
                "https://auth.openai.com/api/accounts/authorize/continue" to ResourceType.XHR,
                "https://sentinel.openai.com/sentinel/sdk.js" to ResourceType.SCRIPT,
                "https://challenges.cloudflare.com/turnstile/v0/api.js" to ResourceType.SCRIPT,
            ),
        )
        val blocked = need.flatMap { (page, urls) -> urls.filter { (u, t) -> shields.match(req(u, page, t)) == Verdict.BLOCK }.map { "$page: ${it.first}" } }
        assertTrue("blocked:\n" + blocked.joinToString("\n"), blocked.isEmpty())
        // Their pages, and the steps between them, open.
        for (u in listOf(
            "https://auth.openai.com/api/accounts/authorize?client_id=1&redirect_uri=x&response_type=code", "https://auth.openai.com/log-in",
            "https://auth.openai.com/email-verification", "https://chatgpt.com/api/auth/callback/openai?code=1", "https://claude.ai/magic-link", "https://claude.ai/new",
        )) assertTrue("page blocked: $u", !shields.blocksDocument(u, u.toHttpUrl().host))
    }

    @Test fun signInPagesOpenAsPagesAndPopups() {
        val pages = listOf(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=1&redirect_uri=x&response_type=code",
            "https://accounts.google.com/v3/signin/identifier?flowName=GlifWebSignIn",
            "https://appleid.apple.com/auth/authorize?client_id=x",
            "https://login.microsoftonline.com/common/oauth2/v2.0/authorize?client_id=1",
            "https://www.facebook.com/v19.0/dialog/oauth?client_id=1",
            "https://github.com/login/oauth/authorize?client_id=1",
        )
        for (url in pages) {
            val host = url.toHttpUrl().host
            assertTrue("page blocked: $url", !shields.blocksDocument(url, host))
            assertTrue("popup blocked: $url", !shields.blocksPopup(url, host, "shop.example.com"))
        }
    }

    @Test fun facebookTrackingIsStillBlockedOnOtherSites() {
        // The fix for Facebook Login mustn't let its tracking pixel back in.
        for (url in listOf(
            "https://connect.facebook.net/en_US/fbevents.js",
            "https://connect.facebook.net/signals/config/123456789?v=2.9.1",
            "https://www.facebook.com/tr/?id=123&ev=PageView",
        )) assertEquals("expected block: $url", Verdict.BLOCK, shields.match(req(url, "shop.example.com")))
    }
}
