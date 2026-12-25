package app.cookies.browser.security

import android.content.Intent
import android.net.Uri

/** What may pass between web pages, other apps and Cookies' own files. */
object Borders {
    /** Schemes that reach into this phone's files or run code, whoever opens them. */
    private val INSIDE = setOf("file", "content", "javascript", "data", "blob", "about", "android.resource", "jar", "filesystem", "view-source")

    /**
     * An intent a page asked for ("intent:" links and other apps' own schemes), limited to what a link in any
     * browser can do: only screens that are meant to be opened from the web, chosen by Android and not by the
     * page, with nothing of Cookies' handed over. Null when it may not go out at all.
     */
    fun outgoing(intent: Intent, ownPackage: String): Intent? {
        val scheme = intent.data?.scheme?.lowercase()
        if (scheme in INSIDE) return null
        // A page has no business with Cookies' own screens: it's already in one.
        if (intent.`package` == ownPackage || intent.component?.packageName == ownPackage) return null
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null
        intent.clipData = null
        // "Let the other app read this address" is a flag too, and an address could be one of ours.
        intent.flags = 0
        return intent
    }

    /**
     * The files a file picker gave back, for a page to upload. Any app can offer itself as a picker, and answer
     * with the address of one of Cookies' own files (its passwords, its cookies) instead of yours: those, and
     * bare file paths, are never passed on.
     */
    fun picked(files: Array<Uri>?, ownPackage: String): Array<Uri>? = files?.filter { u ->
        u.scheme.equals("content", true) && !u.authority.isNullOrEmpty() &&
            // "0@name" is the same provider as "name".
            !u.authority!!.substringAfterLast('@').startsWith(ownPackage, true)
    }?.takeIf { it.isNotEmpty() }?.toTypedArray()
}
