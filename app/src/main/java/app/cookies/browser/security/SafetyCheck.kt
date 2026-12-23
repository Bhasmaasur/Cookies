package app.cookies.browser.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import app.cookies.browser.BrowserController

/** One line of the check in Settings > Security. */
class SafetyItem(val title: String, val detail: String, val ok: Boolean, val fix: String? = null, val action: (() -> Unit)? = null)

/** Whether this phone and Cookies are in shape for banking: what can be found out on the phone, nothing sent anywhere. */
object SafetyCheck {
    /** The web engine gets its security fixes about every month: older than this, some are missing. */
    const val ENGINE_DAYS = 60

    /** Google Safe Browsing works through Play services: some phones don't have it. */
    fun askSafeBrowsing(context: Context, then: (Boolean) -> Unit) {
        runCatching { WebView.startSafeBrowsing(context.applicationContext) { ok -> then(ok == true) } }.onFailure { then(false) }
    }

    fun run(controller: BrowserController, safeBrowsing: Boolean?): List<SafetyItem> {
        val a = controller.activity
        val s = controller.settings
        fun start(i: Intent) = runCatching { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        val out = ArrayList<SafetyItem>()

        val engine = runCatching { WebViewCompat.getCurrentWebViewPackage(a) }.getOrNull()
        val days = engine?.let { ((System.currentTimeMillis() - it.lastUpdateTime) / 86_400_000L).toInt() }
        val version = engine?.versionName?.substringBefore('.').orEmpty()
        out += when {
            engine == null || days == null -> SafetyItem("Web engine", "Couldn\u2019t tell its version. Keep Android System WebView up to date in the Play Store", false)
            days > ENGINE_DAYS -> SafetyItem(
                "Web engine is old", "Version $version, " + (if (days > 3650) "never updated" else "last updated $days days ago") + ". It gets security fixes every month, so update it",
                false, "Update",
            ) {
                if (!start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${engine.packageName}"))))
                    controller.showMessage("Look for Android System WebView in your app store")
            }
            else -> SafetyItem("Web engine updated recently", "Version $version · Check your app store for newer versions", true)
        }
        out += if (controller.hasScreenLock()) SafetyItem("Screen lock is set", "Your saved passwords open only with it", true)
        else SafetyItem("No screen lock", "Anyone holding this phone can open your saved passwords", false, "Set one") { start(Intent(Settings.ACTION_SECURITY_SETTINGS)) }

        val known = controller.shields.threatCount
        out += if (known > 0) SafetyItem("Phishing and scam sites are blocked", "%,d of them, from a list looked at every day".format(known), true)
        else SafetyItem("The list of scam sites isn\u2019t loaded", "Open this page again in a moment", false)

        if (safeBrowsing != null) out += if (safeBrowsing) SafetyItem("Google Safe Browsing is on", "A second list of dangerous sites", true)
        else SafetyItem("Google Safe Browsing isn\u2019t available", "Check Google Play services and WebView. Cookies also uses its own list.", false)

        out += if (s.httpsUpgrade) SafetyItem("HTTPS upgrade is on", "Cookies asks before opening a site that isn\u2019t", true)
        else SafetyItem("Encryption isn\u2019t required", "Sites can open over connections others can read", false, "Turn on") { s.httpsUpgrade = true; controller.onSettingsChanged() }
        if (!s.protectImportant) out += SafetyItem("Banking protection is off", "Turn it on below", false, "Turn on") { s.protectImportant = true; controller.onSettingsChanged() }
        if (!s.warnLookalikes) out += SafetyItem("Warnings about fake copies are off", "Turn them on below", false, "Turn on") { s.warnLookalikes = true }
        return out
    }
}
