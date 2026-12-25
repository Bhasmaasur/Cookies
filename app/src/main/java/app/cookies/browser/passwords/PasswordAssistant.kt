package app.cookies.browser.passwords

import android.os.SystemClock
import android.webkit.HttpAuthHandler
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.LoginMatch
import app.cookies.browser.data.PasswordStore
import app.cookies.browser.data.SavedLogin
import org.json.JSONObject

/** Saved sign-ins offered above the keyboard for the field that has focus. */
class PasswordOffer(
    val tabId: Long,
    val origin: String,
    /** "user", "pass" or "new" (a sign-up or new-password field). */
    val kind: String,
    val maxLength: Int,
    val reply: JavaScriptReplyProxy,
    val matches: List<LoginMatch>,
    val view: WebView?,
    /** Your accounts' addresses, offered for the email box. */
    val accounts: List<app.cookies.browser.data.Account> = emptyList(),
    /** The page isn't encrypted: the bar says so before anything is typed. */
    val unsafe: Boolean = false,
)

/**
 * The built-in password manager's part in browsing: offers saved passwords and strong new ones above
 * the keyboard, fills what you pick, and offers to save a password once a sign-in or sign-up has gone
 * through. Pages report through the start-of-page script; this checks everything they say against
 * the frame's real origin, which WebView supplies, and never fills anything without a tap.
 */
class PasswordAssistant(private val controller: BrowserController, val store: PasswordStore) {
    private val settings get() = controller.settings

    var offer by mutableStateOf<PasswordOffer?>(null)
        private set

    private class Pending(val tabId: Long, val origin: String, val username: String, val password: String, val at: Long) {
        /** The page said the password field was still there afterwards: most likely a wrong password. */
        var stayed = false
    }
    private val pending = HashMap<Long, Pending>()
    /** The username typed on the first page of a two-step sign-in (Google, Microsoft…), per origin. */
    private val recentUser = HashMap<String, Pair<String, Long>>()
    /** The last username typed into a sign-in form in each tab, and when (for adding the account it signed in to). */
    private val typed = HashMap<Long, Pair<String, Long>>()

    /** The username typed into a sign-in form in [tabId] in the last [TYPED_MS], if any. */
    fun typedBy(tabId: Long): String? =
        typed[tabId]?.takeIf { SystemClock.uptimeMillis() - it.second < TYPED_MS }?.first
    private var hideToken = 0

    /** A message from the page script ("pw…"). [origin] is the frame's, from WebView, not from the page. */
    fun onMessage(tab: BrowserTab, view: WebView?, origin: String, obj: JSONObject, reply: JavaScriptReplyProxy) {
        val o = PasswordStore.normalizeOrigin(origin) ?: return
        val now = SystemClock.uptimeMillis()
        when (obj.optString("t")) {
            "pwf" -> onFocus(tab, view, o, obj.optString("k"), obj.optInt("m"), reply)
            "pwb" -> {
                val token = ++hideToken
                controller.mainHandler.postDelayed({ if (token == hideToken) offer = null }, 350)
            }
            "pwu" -> obj.optString("u").trim().takeIf { it.isNotEmpty() && it.length < 200 }?.let { recentUser[o] = it to now; typed[tab.id] = it to now }
            "pws" -> {
                warnIfReused(o, obj.optString("p"))
                if (!settings.savePasswords || store.isNever(o) || store.unreadable) return
                val p = obj.optString("p")
                if (p.isEmpty() || p.length > 500) return
                var u = obj.optString("u").trim()
                if (u.isEmpty()) recentUser[o]?.let { (name, at) -> if (now - at < 10 * 60_000) u = name }
                if (u.isNotEmpty()) typed[tab.id] = u to now
                if (u.isEmpty()) {
                    // A change-password form has no username: it's the saved account whose password
                    // was the current one, or the only one saved here.
                    val old = obj.optString("o")
                    val here = store.matches(o).filter { it.exact }.map { it.login }
                    (here.firstOrNull { old.isNotEmpty() && it.password == old } ?: here.singleOrNull())?.let { u = it.username }
                }
                when (store.outcome(o, u, p)) {
                    PasswordStore.Outcome.SAME -> store.find(o, u)?.let { store.markUsed(it.id) }
                    else -> pending[tab.id] = Pending(tab.id, o, u, p, now)
                }
            }
            "pwok" -> promptIfPending(tab)
            "pwstay" -> pending[tab.id]?.stayed = true // still on the form: wait for "pwok" or leaving
            "pwgo" -> pending[tab.id]?.stayed = false // left the page while it was being checked
        }
    }

    private val reuseTold = HashSet<String>()

    /**
     * The password you use at your bank, just typed into another site: either a fake copy of the bank, or
     * a password used twice, which then is as safe as the weaker of the two. Said once for each.
     */
    private fun warnIfReused(origin: String, password: String) {
        if (password.length < 6) return
        val here = PasswordStore.hostOf(origin)
        val own = store.logins.filter { it.password == password }
        if (own.any { UrlUtils.sameSite(it.host, here) }) return
        val theirs = own.firstOrNull { controller.safety.isProtected(it.host) } ?: return
        val who = app.cookies.browser.security.SafeSites.knownAt(theirs.host)
        if (who != null && who === app.cookies.browser.security.SafeSites.knownAt(here)) return // the same bank's other address
        if (!reuseTold.add(theirs.id + "|" + UrlUtils.site(here))) return
        val name = who?.name ?: theirs.host.removePrefix("www.")
        controller.whenCalm(first = true) {
            controller.showMessage("That was your $name password, on ${here.removePrefix("www.")}. If you didn\u2019t mean to, change it at $name now")
        }
    }

    private fun onFocus(tab: BrowserTab, view: WebView?, origin: String, kind: String, maxLength: Int, reply: JavaScriptReplyProxy) {
        hideToken++
        if (tab.id != controller.front?.id) return
        val matches = if (settings.fillPasswords) store.matches(origin) else emptyList()
        val canSuggest = kind == "new" && settings.savePasswords && origin.startsWith("https://")
        // Your accounts' addresses, for the email box of any site's sign-in or sign-up (not the ones
        // already offered with a saved password, and not in private tabs or with Tor).
        val saved = matches.map { it.login.username.lowercase() }.toSet()
        val emails = if (kind == "user" && settings.offerAccountEmails && !tab.isPrivate && !settings.useTor && origin.startsWith("https://"))
            controller.accounts.store.emailsFor(PasswordStore.hostOf(origin)).filter { it.email.lowercase() !in saved }.take(4)
        else emptyList()
        val unsafe = origin.startsWith("http://") && UrlUtils.canUpgrade("$origin/")
        offer = if (matches.isEmpty() && !canSuggest && emails.isEmpty() && !unsafe) null
        else PasswordOffer(tab.id, origin, kind, maxLength, reply, if (kind == "new") emptyList() else matches, view, emails, unsafe)
    }

    /** Fills one of your accounts' addresses into the sign-in form's email box (nothing else). */
    fun fillEmail(email: String) {
        val o = offer ?: return
        if (o.tabId != controller.front?.id) { offer = null; return }
        runCatching { o.reply.postMessage("pwfill:" + JSONObject().put("u", email).put("p", "")) }
        offer = null
    }

    /** Fills [login] into the form that asked, after the screen lock if that's turned on. */
    fun fill(login: SavedLogin) {
        val o = offer ?: return
        if (o.tabId != controller.front?.id) { offer = null; return }
        val go = {
            runCatching { o.reply.postMessage("pwfill:" + JSONObject().put("u", login.username).put("p", login.password)) }
            store.markUsed(login.id)
            offer = null
        }
        // A bank's password always waits for your fingerprint, face or screen lock.
        if (settings.authBeforeFill || controller.safety.isProtected(login.host)) controller.withDeviceAuth("Fill your password for ${login.host.removePrefix("www.")}") { go() } else go()
    }

    /** Fills a new strong password into the sign-up form's password fields (and its "confirm" field). */
    fun suggestStrong() {
        val o = offer ?: return
        val pw = PasswordStore.generate(o.maxLength)
        runCatching { o.reply.postMessage("pwgen:" + JSONObject().put("p", pw)) }
        offer = null
        controller.showMessage("Strong password filled in. You'll be asked to save it after you sign up.")
    }

    fun dismissOffer() { offer = null }

    /** A new page started in [tab]: what was offered for the old one no longer applies. */
    fun onPageStarted(tab: BrowserTab) {
        if (offer?.tabId == tab.id) offer = null
    }

    /**
     * A page finished loading in [tab] after a form with a password was sent. If the new page has no
     * password field, the sign-in went through: offer to save. If it has one, it most likely failed.
     */
    fun onPageFinished(tab: BrowserTab, view: WebView) {
        authSave?.takeIf { it.tabId == tab.id }?.let { a ->
            authSave = null
            if (store.outcome(a.origin, a.username, a.password) != PasswordStore.Outcome.SAME) save(a.origin, a.username, a.password)
        }
        val p = pending[tab.id] ?: return
        if (p.stayed || SystemClock.uptimeMillis() - p.at > 60_000) { pending.remove(tab.id); return }
        runCatching {
            view.evaluateJavascript(HAS_PASSWORD_FIELD) { r ->
                if (pending[tab.id] !== p) return@evaluateJavascript
                if (r == "true") pending.remove(tab.id) else promptIfPending(tab)
            }
        }
    }

    /**
     * A sign-in window closes itself once it's done ([done]): that counts as having worked. The offer to
     * save waits until the page behind it has taken over, instead of covering it just as it signs you in.
     */
    fun onTabClosed(tab: BrowserTab, done: Boolean = true, wasWindow: Boolean = false) {
        if (offer?.tabId == tab.id) offer = null
        typed.remove(tab.id)
        val p = pending.remove(tab.id) ?: return
        if (!done || p.stayed || SystemClock.uptimeMillis() - p.at >= 60_000) return
        if (wasWindow) controller.whenCalm(first = true) { prompt(p) } else prompt(p)
    }

    private fun promptIfPending(tab: BrowserTab) {
        val p = pending.remove(tab.id) ?: return
        if (SystemClock.uptimeMillis() - p.at > 60_000) return
        // Signing in goes on for a few pages after the password: the question comes when it's over.
        controller.whenCalm(first = true) { prompt(p) }
    }

    private fun prompt(p: Pending) {
        if (store.isNever(p.origin)) return
        val outcome = store.outcome(p.origin, p.username, p.password)
        if (outcome == PasswordStore.Outcome.SAME) return
        val sheet = Sheet.SavePassword(p.origin, p.username, p.password, update = outcome == PasswordStore.Outcome.UPDATE)
        if (controller.sheet == null && !controller.editingAddress) controller.sheet = sheet
        else controller.showMessage(
            (if (sheet.update) "Update the password for " else "Save the password for ") + PasswordStore.hostOf(p.origin).removePrefix("www.") + "?",
            if (sheet.update) "Update" else "Save",
        ) { save(sheet.origin, sheet.username, sheet.password) }
    }

    fun save(origin: String, username: String, password: String) {
        if (store.unreadable) { controller.showMessage("Passwords can't be saved right now: open Passwords in Settings"); return }
        if (store.save(origin, username, password) != null) controller.showMessage("Password saved")
    }

    fun never(origin: String) {
        store.addNever(origin)
        controller.showMessage("Cookies won't offer to save passwords on ${PasswordStore.hostOf(origin).removePrefix("www.")}")
    }

    // ------------------------------------------------------- HTTP sign-in

    private var lastAuth: Triple<String, String, Long>? = null
    /** Credentials given to a site's own sign-in dialog, saved once its page loads (so they worked). */
    private class AuthSave(val tabId: Long, val origin: String, val username: String, val password: String)
    private var authSave: AuthSave? = null

    /** The person answered the HTTP sign-in sheet. */
    fun answerHttpAuth(s: Sheet.HttpAuth, username: String, password: String, keep: Boolean) {
        runCatching { s.handler.proceed(username, password) }
        authSave = if (keep && password.isNotEmpty() && !store.isNever(s.origin)) AuthSave(s.tabId, s.origin, username, password) else null
    }

    /**
     * A site asked for a username and password itself, in a browser dialog ("HTTP authentication",
     * used by routers, intranets and some staging sites). WebView cancels these by default, so the page
     * just failed; now a sheet asks, filled from saved passwords when there are any.
     */
    fun onHttpAuth(tab: BrowserTab, view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
        // The dialog doesn't say whether the address was http or https: take it from the page asked for.
        val asked = listOfNotNull(tab.url, view.url).firstOrNull { UrlUtils.host(it).equals(host, ignoreCase = true) }
        val scheme = if (asked?.startsWith("http://") == true) "http" else "https"
        val origin = "$scheme://${host.lowercase()}"
        val now = SystemClock.uptimeMillis()
        val again = lastAuth?.let { (h, r, at) -> h == host && r == realm && now - at < 30_000 } == true
        lastAuth = Triple(host, realm, now)
        if (again) authSave = null // asked again: what was given didn't work
        // Filled in only for the page you're on: for a picture or frame from elsewhere there's no telling whether
        // it was asked for over an encrypted connection. A bank's always waits for your screen lock, so not here.
        val saved = if (settings.fillPasswords && asked != null && !settings.authBeforeFill && !controller.safety.isProtected(host))
            store.matches(origin).firstOrNull { it.exact }?.login else null
        if (controller.sheet != null) { handler.cancel(); return }
        controller.sheet = Sheet.HttpAuth(tab.id, origin, realm, handler, saved?.username.orEmpty(), if (again) "" else saved?.password.orEmpty(), failed = again)
    }

    companion object {
        /** How long what was typed into a sign-in form counts for the account it signed in to. */
        const val TYPED_MS = 15 * 60_000L

        /** Whether the page now shows a password field (then the sign-in most likely didn't go through). */
        const val HAS_PASSWORD_FIELD = """(function(){try{var l=document.querySelectorAll('input[type=password]');for(var i=0;i<l.length;i++){var r=l[i].getBoundingClientRect();if(r.width>2&&r.height>2)return true;}}catch(e){}return false;})()"""
    }
}
