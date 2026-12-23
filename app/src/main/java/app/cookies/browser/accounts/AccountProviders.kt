package app.cookies.browser.accounts

import android.net.Uri

/**
 * The services an account can come from: their sign-in, inbox and account pages, the email
 * addresses they give out, and how to tell their sign-in pages from the rest of their sites.
 *
 * Cookies has no account server of its own, so "adding an account" means signing in to the
 * service's own site inside Cookies, the way you would in any browser. Once you have, the service
 * remembers you there: a site's "Sign in with Google / Microsoft / Apple" button then only asks
 * which account to use.
 */
enum class AccountProvider(
    val label: String,
    /** The letter on its badge (no logos are drawn: just the name's letter on its colour). */
    val letter: String,
    val color: Long,
    /** Addresses ending in these domains belong to this service (a trailing "." means any ending: yahoo.co.uk). */
    private val emailDomains: List<String>,
    /** Its sign-in page. */
    val signInUrl: String,
    val inboxUrl: String?,
    val manageUrl: String?,
    /** A page that signs you out of the service in this browser, where it has a plain one. */
    val signOutUrl: String?,
    /** Its sites: a page on one of these that isn't a sign-in page means you're signed in. */
    private val siteDomains: List<String>,
    /** The address-name domain added to a bare username typed in its sign-in page. */
    private val defaultDomain: String?,
) {
    GOOGLE(
        "Google", "G", 0xFF4285F4,
        listOf("gmail.com", "googlemail.com"),
        "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmyaccount.google.com%2F",
        "https://mail.google.com/mail/", "https://myaccount.google.com/", "https://accounts.google.com/Logout",
        listOf("google.com"), "gmail.com",
    ),
    MICROSOFT(
        "Microsoft", "M", 0xFF0F6CBD,
        listOf("outlook.", "hotmail.", "live.", "msn.com", "passport.com", "windowslive.com"),
        "https://login.live.com/",
        "https://outlook.live.com/mail/", "https://account.microsoft.com/", "https://login.live.com/logout.srf",
        listOf("microsoft.com", "live.com", "outlook.com", "office.com", "microsoft365.com", "cloud.microsoft", "microsoftonline.com"), null,
    ),
    APPLE(
        "Apple", "A", 0xFF3A3A3C,
        listOf("icloud.com", "me.com", "mac.com"),
        "https://account.apple.com/sign-in",
        "https://www.icloud.com/mail/", "https://account.apple.com/account/manage", null,
        listOf("apple.com", "icloud.com"), null,
    ),
    PROTON(
        "Proton", "P", 0xFF6D4AFF,
        listOf("proton.me", "protonmail.com", "protonmail.ch", "pm.me"),
        "https://account.proton.me/login",
        "https://mail.proton.me/", "https://account.proton.me/", null,
        listOf("proton.me"), "proton.me",
    ),
    TUTA(
        "Tuta", "T", 0xFFD23F31,
        listOf("tuta.com", "tutanota.com", "tutanota.de", "tutamail.com", "tuta.io", "keemail.me"),
        "https://app.tuta.com/login",
        "https://app.tuta.com/mail", "https://app.tuta.com/settings", null,
        listOf("tuta.com"), null,
    ),
    ZOHO(
        "Zoho", "Z", 0xFFE42527,
        listOf("zoho.com", "zohomail.com", "zoho.in", "zohomail.in", "zoho.eu", "zohomail.eu", "zoho.com.au", "zohomail.com.au", "zoho.jp"),
        "https://accounts.zoho.com/signin?servicename=VirtualOffice&serviceurl=https%3A%2F%2Fmail.zoho.com%2F",
        "https://mail.zoho.com/", "https://accounts.zoho.com/home", null,
        listOf("zoho.com", "zoho.eu", "zoho.in", "zoho.com.au", "zoho.jp"), null,
    ),
    YAHOO(
        "Yahoo", "Y", 0xFF6001D2,
        listOf("yahoo.", "ymail.com", "rocketmail.com", "myyahoo.com"),
        "https://login.yahoo.com/?done=https%3A%2F%2Fmail.yahoo.com%2F",
        "https://mail.yahoo.com/", "https://login.yahoo.com/account/personalinfo", null,
        listOf("yahoo.com"), "yahoo.com",
    ),
    /** Any other email: its own webmail, if it has one. */
    OTHER(
        "Email", "@", 0xFF5F6368,
        emptyList(), "", null, null, null, emptyList(), null,
    );

    /** Where to sign in to another account when one of this service's is already signed in. */
    fun addAnotherUrl(): String = when (this) {
        GOOGLE -> "https://accounts.google.com/AddSession?continue=https%3A%2F%2Fmyaccount.google.com%2F"
        else -> signInUrl
    }

    fun ownsEmail(email: String): Boolean {
        val domain = email.substringAfterLast('@', "").lowercase().trim()
        if (domain.isEmpty()) return false
        return emailDomains.any { d -> if (d.endsWith(".")) domain.startsWith(d) else domain == d }
    }

    /** Whether [host] is one of this service's sites. */
    fun ownsHost(host: String): Boolean {
        val h = host.lowercase()
        return siteDomains.any { h == it || h.endsWith(".$it") }
    }

    /** Whether [url] is this service's sign-in page (or a step of it: password, code, passkey, consent). */
    fun isSignInPage(url: String): Boolean {
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = u.host?.lowercase() ?: return false
        val path = (u.path ?: "/").lowercase()
        return when (this) {
            GOOGLE -> host == "accounts.google.com" && !path.startsWith("/b/")
            MICROSOFT -> host == "login.live.com" || host == "login.microsoftonline.com" || host == "login.microsoft.com"
            APPLE -> host == "idmsa.apple.com" ||
                (host == "account.apple.com" && path.startsWith("/sign-in")) ||
                (host == "appleid.apple.com" && (path.startsWith("/sign-in") || path.startsWith("/auth/")))
            // account.proton.me/ itself only sends you on (to sign in, or to your settings at /u/…).
            PROTON -> host == "account.proton.me" &&
                listOf("/login", "/signup", "/mail", "/calendar", "/drive", "/pass", "/authorize", "/reset", "/vpn").any { path.startsWith(it) }
            TUTA -> host == "app.tuta.com" && (path == "/" || path.startsWith("/login") || path.startsWith("/signup"))
            ZOHO -> host.startsWith("accounts.zoho.") && (path.startsWith("/signin") || path.startsWith("/password") || path.startsWith("/oauth"))
            YAHOO -> host == "login.yahoo.com" && !path.startsWith("/account/personalinfo") && !path.startsWith("/account/security") &&
                !path.startsWith("/myaccount")
            OTHER -> false
        }
    }

    /**
     * The address to keep for what was typed in this service's sign-in page: a bare username gets
     * the service's own domain (Proton and Yahoo take "name" for "name@proton.me"); a phone number,
     * or anything else that isn't an address, gives nothing.
     */
    fun emailFrom(typed: String): String? {
        val t = typed.trim()
        if (t.isEmpty() || t.length > 120 || t.any { it.isWhitespace() }) return null
        if (t.contains('@')) return t.takeIf { looksLikeEmail(it) }?.lowercase()
        if (defaultDomain == null || t.all { it.isDigit() || it == '+' || it == '-' }) return null
        return "$t@$defaultDomain".lowercase().takeIf { looksLikeEmail(it) }
    }

    companion object {
        /** The services with a sign-in page of their own, in the order they're offered. */
        val withSignIn: List<AccountProvider> = entries.filter { it != OTHER }

        /** The service an email address belongs to (OTHER for the rest: a company's or a school's, GMX, Fastmail…). */
        fun forEmail(email: String): AccountProvider = withSignIn.firstOrNull { it.ownsEmail(email) } ?: OTHER

        /** The service whose sign-in page [url] is, if any. */
        fun signInPageOf(url: String): AccountProvider? = withSignIn.firstOrNull { it.isSignInPage(url) }

        /** The service whose site [host] is, if any. */
        fun ofHost(host: String): AccountProvider? = withSignIn.firstOrNull { it.ownsHost(host) }

        fun looksLikeEmail(s: String): Boolean {
            val at = s.indexOf('@')
            if (at <= 0 || at != s.lastIndexOf('@')) return false
            val domain = s.substring(at + 1)
            return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.') && s.length <= 254 &&
                s.none { it.isWhitespace() || it == '<' || it == '>' || it == '"' || it == ',' }
        }

        /**
         * The webmail of addresses from other services Cookies knows, for "Open inbox". For other
         * addresses (a company's, a school's) the person can type it in.
         */
        fun webmailFor(email: String): String? {
            val d = email.substringAfterLast('@', "").lowercase()
            return when {
                d in setOf("gmx.com", "gmx.us", "gmx.co.uk") -> "https://www.gmx.com/"
                d in setOf("gmx.de", "gmx.net", "gmx.at", "gmx.ch") -> "https://www.gmx.net/"
                d == "web.de" -> "https://web.de/"
                d == "mail.com" -> "https://www.mail.com/"
                d in setOf("fastmail.com", "fastmail.fm") -> "https://app.fastmail.com/"
                d in setOf("yandex.com", "yandex.ru", "ya.ru") -> "https://mail.yandex.com/"
                d in setOf("aol.com", "aim.com") -> "https://mail.aol.com/"
                d == "mailbox.org" -> "https://login.mailbox.org/"
                d in setOf("posteo.de", "posteo.net") -> "https://posteo.de/"
                d == "hey.com" -> "https://app.hey.com/"
                d in setOf("mail.ru", "inbox.ru", "list.ru", "bk.ru") -> "https://e.mail.ru/"
                d == "gmx.fr" -> "https://www.gmx.fr/"
                else -> forEmail(email).takeIf { it != OTHER }?.inboxUrl
            }
        }
    }
}
