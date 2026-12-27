package app.cookies.browser.accounts

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.Account
import app.cookies.browser.data.AccountStore
import app.cookies.browser.passwords.PasswordAssistant
import app.cookies.browser.ui.Buzz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Accounts in browsing. Adding one opens the service's own sign-in page in a window over the screen
 * you're on: you sign in there (Cookies never sees that password unless you save it in Passwords), and
 * it closes by itself once you have. The service then keeps you signed in inside Cookies, so other sites' "Sign in with Google / Microsoft /
 * Apple" only ask which account to use, and your addresses are offered above the keyboard in
 * sites' sign-in and sign-up forms.
 *
 * Cookies notices a sign-in the way you'd see it: the tab was on the service's sign-in page, then
 * moved on to the service's own site (or back to the site that asked) with no password box left.
 * When you sign in to one of these services anywhere, it offers once to add that account.
 */
class AccountAssistant(private val controller: BrowserController, val store: AccountStore) {

    /** A tab on a service's sign-in page: for an account being added ([accountId]), or by itself. */
    private class Watch(val accountId: String?, val provider: AccountProvider, var sawSignIn: Boolean, var at: Long)

    private val watches = HashMap<Long, Watch>()

    /** Whether the page in [view] still asks for a password (a wrong one, or another step). Tests replace it. */
    internal var stillAsking: (WebView, (Boolean) -> Unit) -> Unit = { v, then ->
        runCatching { v.evaluateJavascript(PasswordAssistant.HAS_PASSWORD_FIELD) { then(it == "true") } }.onFailure { then(false) }
    }

    // ---------------------------------------------------------------- adding and signing in

    /**
     * Adds an account and opens its service's sign-in page in a window (or, for an address from
     * another service, its webmail when there is one). An address typed under "Other email" that
     * belongs to a known service (a Gmail address) is taken as that service's.
     */
    fun add(provider: AccountProvider, email: String, name: String = "", webmail: String? = null): Account {
        val e = email.trim().lowercase()
        val p = if (provider == AccountProvider.OTHER && e.isNotEmpty()) AccountProvider.forEmail(e) else provider
        val mail = if (p == AccountProvider.OTHER) webmail?.trim()?.takeIf { it.startsWith("https://") } ?: AccountProvider.webmailFor(e) else null
        val already = store.find(p, e)?.takeIf { e.isNotEmpty() }
        val a = store.add(p, e, name, mail)
        controller.buzz(Buzz.CONFIRM)
        if (already?.signedIn == true) {
            controller.sheet = null
            controller.showMessage("${a.title} is already added")
        } else signIn(a)
        return a
    }

    /** Opens the account's service to sign in: its sign-in page, or for other addresses their webmail. */
    fun signIn(a: Account) {
        controller.sheet = null
        if (a.provider == AccountProvider.OTHER) {
            val inbox = a.inbox
            if (inbox == null) { controller.showMessage("Added ${a.title}"); return }
            controller.newTab(inbox, select = true)
            return
        }
        // A second account of a service that's already signed in needs its "add another account" page.
        val another = store.items.any { it.id != a.id && it.provider == a.provider && it.signedIn }
        val tab = controller.openOver(if (another) a.provider.addAnotherUrl() else a.provider.signInUrl)
        watches[tab.id] = Watch(a.id, a.provider, false, SystemClock.uptimeMillis())
    }

    fun openInbox(a: Account) {
        val url = a.inbox ?: return
        controller.sheet = null
        controller.newTab(url, select = true)
    }

    fun manage(a: Account) {
        val url = a.provider.manageUrl ?: a.inbox ?: return
        controller.sheet = null
        controller.newTab(url, select = true)
    }

    /**
     * Signs out of the account's service in Cookies. Google and Microsoft have a page that does it
     * (for every account of theirs in this browser); for the others, their account page opens, with
     * its Sign out.
     */
    fun signOut(a: Account) {
        controller.sheet = null
        val out = a.provider.signOutUrl
        if (out != null) {
            controller.newTab(out, select = true)
            store.markAllSignedOut(a.provider)
            controller.showMessage("Signing out of ${a.provider.label} in Cookies")
        } else {
            (a.provider.manageUrl ?: a.inbox)?.let { controller.newTab(it, select = true) }
            store.markSignedIn(a.id, false)
            controller.showMessage("Use Sign out on ${a.provider.label}'s page")
        }
    }

    /** Takes the account out of Cookies. Signing out of the service is separate (see [signOut]). */
    fun remove(a: Account) {
        controller.sheet = null
        store.remove(a.id) ?: return
        photos.remove(a.id)
        if (a.signedIn && a.provider.signOutUrl != null) {
            controller.showMessage("Removed. You're still signed in to ${a.provider.label} in Cookies", "Sign out") { signOut(a) }
        } else controller.showMessage("Removed ${a.title}")
    }

    // ---------------------------------------------------------------- noticing sign-ins

    /** A page finished in [tab], or a site changed its address by itself. */
    fun onPage(tab: BrowserTab, view: WebView, url: String) {
        if (tab.isPrivate || !url.startsWith("https://")) return
        schedulePicture(tab, view, url)
        val now = SystemClock.uptimeMillis()
        AccountProvider.signInPageOf(url)?.let { p ->
            val w = watches[tab.id]
            if (w != null && w.provider == p) { w.sawSignIn = true; w.at = now }
            else watches[tab.id] = Watch(null, p, true, now)
            return
        }
        val w = watches[tab.id] ?: return
        if (now - w.at > WATCH_MS) { watches.remove(tab.id); return }
        if (!w.sawSignIn) return
        val host = UrlUtils.host(url)
        val typed = controller.passwords.typedBy(tab.id)
        // On another site (the one that asked, after "Sign in with…"): only when something was typed
        // into the sign-in page, so just leaving it isn't taken for signing in.
        if (!w.provider.ownsHost(host) && typed == null) return
        stillAsking(view) { asking -> if (!asking && watches[tab.id] === w) signedIn(w, typed) }
    }

    /** A sign-in window closes itself once it's [done]: that counts as signed in, if something was typed. */
    fun onTabClosed(tab: BrowserTab, done: Boolean = true) {
        val w = watches.remove(tab.id) ?: return
        if (!done) return
        val typed = controller.passwords.typedBy(tab.id) ?: return
        if (w.sawSignIn && SystemClock.uptimeMillis() - w.at < WATCH_MS) signedIn(w, typed)
    }

    /** You typed a new address in [tab]: whatever sign-in page it showed was left. */
    fun onTyped(tab: BrowserTab) { watches.remove(tab.id) }

    private fun signedIn(w: Watch, typed: String?) {
        val tabId = watches.entries.firstOrNull { it.value === w }?.key
        watches.entries.removeAll { it.value === w }
        val p = w.provider
        val email = typed?.let { p.emailFrom(it) }
        if (w.accountId != null) {
            var a = store.get(w.accountId) ?: return
            if (a.email.isBlank() && email != null && store.find(p, email) == null) a = a.copy(email = email)
            refreshed.remove(a.id)
            store.update(a.copy(signedIn = true, signedInAt = System.currentTimeMillis()))
            if (p == AccountProvider.GOOGLE) { notBefore = 0L; controller.mainHandler.postDelayed({ findPictures() }, 1_200) }
            controller.buzz(Buzz.CONFIRM)
            controller.showMessage("Signed in to ${p.label}" + if (a.email.isNotBlank()) " as ${a.email}" else "")
            // Done with it: back to where you were, once its page has shown that it worked.
            controller.windows.firstOrNull { it.id == tabId }?.let { win ->
                controller.mainHandler.postDelayed({ controller.closeTab(win, byPage = true) }, 900)
            }
            return
        }
        if (email == null) return
        store.find(p, email)?.let { store.markSignedIn(it.id, true); if (p == AccountProvider.GOOGLE) { notBefore = 0L; findPictures() }; return }
        if (store.isDeclined(email)) return
        store.decline(email) // asked once: adding takes it back off the list
        controller.whenCalm {
            controller.showMessage("Add $email to your accounts in Cookies?", "Add") {
                store.add(p, email, signedIn = true)
                findPictures()
                controller.front?.takeIf { it.id == tabId && !it.isPrivate }?.let { active ->
                    active.webView?.let { v -> v.url?.let { url -> schedulePicture(active, v, url) } }
                }
                controller.buzz(Buzz.CONFIRM)
                controller.showMessage("Added. Sites will offer it when they ask you to sign in")
            }
        }
    }

    /** Site data was cleared: every service signed you out. */
    fun onSiteDataCleared() = store.markAllSignedOut()

    // ---------------------------------------------------------------- pictures

    private val syncing = mutableSetOf<String>()
    private val refreshed = mutableMapOf<String, Long>()

    private fun schedulePicture(tab: BrowserTab, view: WebView, url: String) {
        val p = ProfilePicture.provider(url) ?: return
        if (tab.isPrivate || store.items.none { it.provider == p && it.syncPhoto }) return
        fun current() = tab.webView === view && controller.front === tab && !controller.safety.locked &&
            tab.error == null && view.url == url && !tab.isPrivate
        // Some providers render the account button after the document is loaded.
        for (delay in listOf(150L, 650L, 2600L)) controller.mainHandler.postDelayed({
            if (current() && store.items.any { ProfilePicture.matches(it, p, it.email) && due(it.id) }) {
                view.evaluateJavascript(ProfilePicture.SCRIPT) { raw ->
                    if (!current() || raw == null || raw.length > 67000) return@evaluateJavascript
                    val result = runCatching { org.json.JSONObject(raw) }.getOrNull() ?: return@evaluateJavascript
                    val address = result.optString("email")
                    val account = store.items.firstOrNull { ProfilePicture.matches(it, p, address) } ?: return@evaluateJavascript
                    if (due(account.id)) saveFromProvider(account, result.optString("picture"))
                }
            }
        }, delay)
    }

    private fun due(id: String): Boolean = id !in syncing &&
        (refreshed[id]?.let { SystemClock.elapsedRealtime() - it >= 6 * 60 * 60_000L } ?: true)

    /** Google's answer to which accounts are signed in here, and a picture by its address. Tests replace them. */
    internal var askGoogle: ((String?) -> Unit) -> Unit = { then -> GoogleAccounts.ask(controller.activity, then) }
    internal var load: (AccountProvider, String) -> android.graphics.Bitmap? = { p, src -> ProfilePicture.decode(p, src, controller.app.http) }
    /** Who waits for Google's answer: the account asked for (or none in particular), and what then. */
    private val waiting = ArrayList<Pair<String?, (Boolean) -> Unit>>()
    /** No answer: not again before this. */
    private var notBefore = 0L

    /** A Google account that's signed in and has no picture yet, or one from more than a week ago. */
    private fun lacksPicture(a: Account): Boolean = ProfilePicture.matches(a, AccountProvider.GOOGLE, a.email) && due(a.id) &&
        (a.photo == null || File(controller.app.filesDir, a.photo).lastModified() < System.currentTimeMillis() - 7 * 24 * 60 * 60_000L)

    /**
     * Gets the pictures of the signed-in Google accounts from Google, with nothing to see of it. Until now a picture was only
     * found when a Google page with it was open for a while, and the sign-in window closes before that.
     * [then] hears whether there was a picture for [wanted].
     */
    fun findPictures(wanted: Account? = null, then: (Boolean) -> Unit = {}) {
        if (controller.settings.useTor || controller.safety.locked) return then(false)
        if (wanted == null && (SystemClock.elapsedRealtime() < notBefore || store.items.none(::lacksPicture))) return then(false)
        waiting += wanted?.id to then
        if (waiting.size > 1) return
        askGoogle { answer ->
            val found = answer?.let { GoogleAccounts.read(it) }
            if (found == null) notBefore = SystemClock.elapsedRealtime() + 10 * 60_000L
            val asked = waiting.toList(); waiting.clear()
            val got = HashSet<String>()
            if (found != null) for (a in store.items.toList()) {
                if (asked.none { it.first == a.id } && !lacksPicture(a)) continue
                val one = found.firstOrNull { f -> f.emails.any { ProfilePicture.matches(a, AccountProvider.GOOGLE, it) } } ?: continue
                if (one.photo != null) { got += a.id; saveFromProvider(a, one.photo) }
                else refreshed[a.id] = SystemClock.elapsedRealtime() // it has none: no need to ask again today
            }
            asked.forEach { (id, tell) -> tell(id in got) }
        }
    }

    private fun saveFromProvider(a: Account, src: String) {
        if (!syncing.add(a.id)) return
        val app = controller.app
        app.appScope.launch {
            try {
                val item = withContext(Dispatchers.IO) {
                    val bmp = load(a.provider, src) ?: return@withContext null
                    val file = File(app.filesDir, "avatar_" + java.util.UUID.randomUUID() + ".jpg")
                    runCatching {
                        file.outputStream().use { check(bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it)) }
                        file to bmp.asImageBitmap()
                    }.onFailure { file.delete() }.getOrNull()
                } ?: return@launch
                val latest = store.get(a.id)
                if (latest == null || !ProfilePicture.matches(latest, a.provider, a.email) || latest.photo != a.photo || latest.signedInAt != a.signedInAt) {
                    item.first.delete()
                    return@launch
                }
                store.update(latest.copy(photo = item.first.name))
                photos[a.id] = item.second
                refreshed[a.id] = SystemClock.elapsedRealtime()
                a.photo?.let { File(app.filesDir, it).delete() }
            } finally { syncing.remove(a.id) }
        }
    }

    fun editDetails(a: Account, name: String, email: String) {
        val changed = !email.equals(a.email, ignoreCase = true)
        if (changed) {
            refreshed.remove(a.id)
            if (a.syncPhoto) {
                photos.remove(a.id)
                a.photo?.let { File(controller.app.filesDir, it).delete() }
            }
        }
        store.update(a.copy(name = name, email = email,
            photo = if (changed && a.syncPhoto) null else a.photo))
    }

    fun refreshPicture(a: Account) {
        refreshed.remove(a.id)
        val asked = a.copy(syncPhoto = true)
        store.update(asked)
        fun onItsPage() {
            manage(asked)
            controller.showMessage("Looking for a profile photo labelled with your email")
        }
        if (a.provider != AccountProvider.GOOGLE) return onItsPage()
        controller.sheet = null
        findPictures(asked) { got -> if (got) controller.showMessage("Profile photo updated") else onItsPage() }
    }

    val photos = mutableStateMapOf<String, ImageBitmap>()
    /** Picture files already asked for (loaded, loading, or unreadable): each is read once. */
    private val asked = HashSet<String>()

    /** The account's picture, loading it the first time (null until then, or when it has none). */
    fun photoOf(a: Account): ImageBitmap? {
        val name = a.photo ?: return null
        photos[a.id]?.let { return it }
        if (!asked.add(name)) return null
        controller.app.appScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(File(controller.app.filesDir, name).absolutePath)?.asImageBitmap() }.getOrNull()
            }
            if (bmp != null && store.get(a.id)?.photo == name) photos[a.id] = bmp
        }
        return null
    }

    /** Uses a picture from the gallery for the account (made small: it's only ever an avatar). */
    fun setPhoto(id: String, uri: Uri) {
        val a = store.get(id) ?: return
        val ctx = controller.app
        controller.app.appScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val src = android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)
                    val bmp = android.graphics.ImageDecoder.decodeBitmap(src) { d, info, _ ->
                        val side = minOf(info.size.width, info.size.height).coerceAtLeast(1)
                        val scale = PHOTO_PX.toFloat() / side
                        if (scale < 1f) d.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                        d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    val name = "account_${a.id.take(12)}_${System.currentTimeMillis()}.jpg"
                    File(ctx.filesDir, name).outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
                    a.photo?.let { File(ctx.filesDir, it).delete() }
                    name to bmp.asImageBitmap()
                }.getOrNull()
            }
            if (ok == null) { controller.showMessage("Couldn't use that picture"); return@launch }
            store.get(id)?.let { store.update(it.copy(photo = ok.first, syncPhoto = false)) }
            photos[id] = ok.second
        }
    }

    fun removePhoto(id: String) {
        val a = store.get(id) ?: return
        a.photo?.let { File(controller.app.filesDir, it).delete() }
        photos.remove(id)
        store.update(a.copy(photo = null, syncPhoto = false))
    }

    companion object {
        /** How long after a sign-in page a tab's next page still counts as its outcome. */
        const val WATCH_MS = 20 * 60_000L
        const val PHOTO_PX = 256
    }
}
