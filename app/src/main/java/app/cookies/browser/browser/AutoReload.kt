package app.cookies.browser.browser

/**
 * What a failed page load means, from WebView's error text ("net::ERR_…").
 *
 * Phones drop and switch connections all the time: Wi-Fi to mobile data, a lift, a tunnel, a
 * router that resets a connection. Chrome hides most of that by loading the page again by itself
 * (its "auto-reload"); Cookies used to show an error page and wait for a tap.
 */
object NetErrors {
    enum class Kind {
        /** Not a failure at all: the load was replaced by another one (a tap, a redirect, a download). */
        IGNORE,
        /** The connection changed or broke under the page: try again almost at once. */
        BLIP,
        /** Worth trying again by itself after a moment, and as soon as the phone is back online. */
        RETRY,
        /** Trying again won't help by itself (a certificate problem, an address that can't be opened). */
        FINAL,
    }

    private val blips = setOf(
        "NETWORK_CHANGED", "NETWORK_IO_SUSPENDED", "CONNECTION_RESET", "CONNECTION_CLOSED", "CONNECTION_ABORTED",
        "EMPTY_RESPONSE", "QUIC_PROTOCOL_ERROR", "QUIC_HANDSHAKE_FAILED", "HTTP2_PROTOCOL_ERROR",
        "HTTP2_PING_FAILED", "HTTP2_SERVER_REFUSED_STREAM", "SPDY_PROTOCOL_ERROR", "SPDY_PING_FAILED",
        "SOCKET_NOT_CONNECTED", "HTTP_1_1_REQUIRED",
    )

    private val final = setOf(
        "UNKNOWN_URL_SCHEME", "INVALID_URL", "DISALLOWED_URL_SCHEME", "FILE_NOT_FOUND", "ACCESS_DENIED",
        "BLOCKED_BY_CLIENT", "BLOCKED_BY_ADMINISTRATOR", "BLOCKED_BY_RESPONSE", "BLOCKED_BY_ORB",
        "SSL_PROTOCOL_ERROR", "BAD_SSL_CLIENT_AUTH_CERT", "SSL_CLIENT_AUTH_CERT_NEEDED", "CERT_",
        "SSL_", "UNSAFE_REDIRECT", "UNSAFE_PORT", "TOO_MANY_REDIRECTS", "INVALID_RESPONSE",
        "CACHE_MISS", "INVALID_HTTP_RESPONSE", "RESPONSE_HEADERS_TRUNCATED", "CONTENT_DECODING_FAILED",
        "HTTP_RESPONSE_CODE_FAILURE", "INSECURE_RESPONSE",
    )

    private val unanswered = listOf("CONNECTION_REFUSED", "TIMED_OUT", "CONNECTION_RESET", "CONNECTION_CLOSED", "EMPTY_RESPONSE", "SSL_", "CERT_", "CONNECTION_FAILED")

    /** What to say when a site answered with nothing but an error number. */
    fun refusal(code: Int): Pair<String, String> = when (code) {
        404, 410 -> "This page isn\u2019t there" to "The site has no page at this address. It may have moved, or the address is mistyped."
        429 -> "The site asks you to wait" to "It has had too many visits from your connection for now. Try again in a few minutes."
        401, 403, 451 -> "The site doesn\u2019t let you in" to "It turned this connection away (error $code). Signing in, or another network, may help."
        in 500..599 -> "The site has a problem" to "It\u2019s up to the site to fix this (error $code). Try again in a while."
        else -> "The site sent nothing" to "It answered with error $code and no page."
    }

    /** The server is there, but not with encryption (as far as can be told from the error). */
    fun noEncryption(description: String?): Boolean = description.orEmpty().substringAfter("ERR_", "").let { c -> unanswered.any { c.contains(it) } }

    fun kindOf(description: String?): Kind {
        val code = description.orEmpty().substringAfter("ERR_", "").trim()
        if (code.isEmpty()) return Kind.FINAL
        if (code == "ABORTED") return Kind.IGNORE
        if (code in blips) return Kind.BLIP
        if (final.any { if (it.endsWith("_")) code.startsWith(it) else code == it }) return Kind.FINAL
        return Kind.RETRY
    }
}

/**
 * Loads a failed page again by itself, as Chrome does: soon after the failure (at once when the
 * connection merely changed), then after a few seconds, then after half a minute, and straight
 * away when the phone gets its connection back. Only for the tab on screen (a tab in the
 * background waits until you open it), never while the phone is offline (it waits for the
 * connection instead), and never more than [MAX_TRIES] times for one failure.
 */
class AutoReload(
    /** Runs [task] after [delayMs] on the main thread. */
    private val post: (delayMs: Long, task: Runnable) -> Unit,
    private val cancel: (task: Runnable) -> Unit,
    private val online: () -> Boolean,
) {
    private class Pending(val url: String, val kind: NetErrors.Kind, var tries: Int, var task: Runnable?)

    private val pending = HashMap<Long, Pending>()

    /** The tab whose page is on screen; null when the app is in the background. */
    var shownTab: Long? = null
        set(value) {
            field = value
            if (value != null) pending[value]?.let { if (it.task == null) schedule(value, it, soon = true) }
        }

    /** What to do to load the page again (set by the browser). */
    var reload: (tabId: Long, url: String) -> Unit = { _, _ -> }

    /**
     * A tab's page failed with [kind]. Returns true when Cookies will try it again by itself (the
     * error page says so); false for errors that need the person.
     */
    fun onFailed(tabId: Long, url: String, kind: NetErrors.Kind): Boolean {
        if (kind == NetErrors.Kind.IGNORE || kind == NetErrors.Kind.FINAL) { forget(tabId); return false }
        if (!url.startsWith("http://") && !url.startsWith("https://")) { forget(tabId); return false }
        val old = pending[tabId]
        val p = if (old != null && old.url == url) old else { forget(tabId); Pending(url, kind, 0, null) }
        if (p.tries >= MAX_TRIES) { pending[tabId] = p; return false }
        pending[tabId] = p
        schedule(tabId, p, soon = false)
        return true
    }

    /** The tab moved on (a new address, a page that loaded, the tab closed): nothing to try again. */
    fun forget(tabId: Long) {
        pending.remove(tabId)?.task?.let(cancel)
    }

    /** Whether a failure of this tab is waiting to be tried again. */
    fun isWaiting(tabId: Long) = pending[tabId]?.let { it.tries < MAX_TRIES } == true

    /** The phone has a connection again: the page on screen is tried at once. */
    fun onOnline() {
        val id = shownTab ?: return
        val p = pending[id] ?: return
        if (p.tries >= MAX_TRIES) p.tries = MAX_TRIES - 1 // one more chance now that the network is back
        p.task?.let(cancel)
        p.task = null
        schedule(id, p, soon = true)
    }

    private fun schedule(tabId: Long, p: Pending, soon: Boolean) {
        p.task?.let(cancel)
        val delay = when {
            soon -> ONLINE_DELAY_MS
            p.tries == 0 && p.kind == NetErrors.Kind.BLIP -> BLIP_DELAY_MS
            else -> DELAYS_MS[p.tries.coerceAtMost(DELAYS_MS.size - 1)]
        }
        val task = Runnable {
            p.task = null
            if (pending[tabId] !== p) return@Runnable
            // Not on screen, or offline: wait (for the tab to be opened, or for the connection).
            if (shownTab != tabId || !online()) return@Runnable
            p.tries++
            reload(tabId, p.url)
        }
        p.task = task
        post(delay, task)
    }

    companion object {
        const val MAX_TRIES = 4
        const val BLIP_DELAY_MS = 350L
        const val ONLINE_DELAY_MS = 600L
        val DELAYS_MS = longArrayOf(1_000L, 4_000L, 12_000L, 30_000L)
    }
}
