package app.cookies.browser.accounts

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import app.cookies.browser.data.Account
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Read a provider's labelled avatar, never initials guessed from a name or a mail sender.
 * No address is passed into the page. An exact match is checked in the app instead.
 */
internal object ProfilePicture {
    private val providers = mapOf(
        "myaccount.google.com" to AccountProvider.GOOGLE, "mail.google.com" to AccountProvider.GOOGLE,
        "www.google.com" to AccountProvider.GOOGLE, "accounts.google.com" to AccountProvider.GOOGLE,
        "account.microsoft.com" to AccountProvider.MICROSOFT, "outlook.live.com" to AccountProvider.MICROSOFT,
        "outlook.office.com" to AccountProvider.MICROSOFT, "outlook.office365.com" to AccountProvider.MICROSOFT,
        "account.apple.com" to AccountProvider.APPLE, "www.icloud.com" to AccountProvider.APPLE,
        "account.proton.me" to AccountProvider.PROTON, "mail.proton.me" to AccountProvider.PROTON,
        "app.tuta.com" to AccountProvider.TUTA, "accounts.zoho.com" to AccountProvider.ZOHO,
        "mail.zoho.com" to AccountProvider.ZOHO, "mail.yahoo.com" to AccountProvider.YAHOO,
    )
    fun provider(url: String): AccountProvider? {
        val u = url.toHttpUrlOrNull() ?: return null
        if (!u.isHttps || u.port != 443 || u.username.isNotEmpty() || u.password.isNotEmpty()) return null
        return providers[u.host]?.takeUnless { it.isSignInPage(url) }
    }

    fun matches(a: Account, p: AccountProvider, address: String) =
        a.provider == p && a.signedIn && a.syncPhoto && a.email.isNotBlank() && plain(a.email) == plain(address)

    /** One spelling for one mailbox: Gmail takes no notice of dots, so people leave them out when they sign in. */
    private fun plain(address: String): String {
        val e = address.trim().lowercase()
        val name = e.substringBeforeLast('@'); val site = e.substringAfterLast('@')
        return if (site == "gmail.com" || site == "googlemail.com") name.replace(".", "") + "@gmail.com" else e
    }

    const val SCRIPT = """
(function(){
  if(window.top !== window || location.protocol !== 'https:' || document.querySelector('input[type=password]')) return null;
  var buttons = document.querySelectorAll('a[href*="SignOutOptions"],a[href*="myaccount.google.com"],#O365_MainLink_Me,[data-testid*="account-menu"],[aria-label*="account" i],[aria-label*="profile" i],[aria-label*="खाता"],[data-email][role=button]');
  for(var i=0;i<buttons.length && i<30;i++){
    var el=buttons[i], img=el.tagName==='IMG'?el:el.querySelector('img');
    if(!img || !img.complete || img.naturalWidth<16 || img.naturalHeight<16 || !img.getClientRects().length) continue;
    var label=['aria-label','title','data-email'].map(function(k){return el.getAttribute(k)||'';}).join(' ')+' '+(img.alt||'');
    var addresses=label.toLowerCase().match(/[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}/g);
    if(!addresses || new Set(addresses).size!==1) continue;
    var src=img.currentSrc||img.src;
    try {
      var c=document.createElement('canvas'); c.width=c.height=144;
      c.getContext('2d').drawImage(img,0,0,144,144);
      src=c.toDataURL('image/jpeg',0.9);
    } catch(e) {
      if(!/^https:\/\/lh[3-6]\.googleusercontent\.com\/(a-?|ogw)\//.test(src)) continue;
    }
    if(src.length<=65536) return {email:addresses[0], picture:src};
  }
  return null;
})();
"""

    // Some Google avatars are cross-origin. Only fetch the exact public thumbnail from the
    // provider CDN, without cookies, referrer, redirects, query parameters or a lookup by email.
    fun publicThumbnail(p: AccountProvider, src: String): Boolean =
        p == AccountProvider.GOOGLE && src.length <= 1024 &&
            Regex("""https://lh[3-6]\.googleusercontent\.com/((a-?|ogw)/[\w=-]+|-[\w-]+(/[\w-]+){3,5}/photo\.jpg)""").matches(src)

    /** The same picture, as big as it's shown here: what a page has is often only 32 dots wide. */
    fun sharp(src: String): String = if (src.endsWith("/photo.jpg")) src else src.substringBefore('=') + "=s192-c"

    private const val PREFIX = "data:image/jpeg;base64,"
    private const val LIMIT = 256 * 1024
    fun decode(p: AccountProvider, src: String, client: OkHttpClient): Bitmap? = runCatching {
        val bytes = when {
            src.startsWith(PREFIX) && src.length <= 65536 -> Base64.decode(src.substring(PREFIX.length), Base64.DEFAULT)
            publicThumbnail(p, src) -> {
                val plain = client.newBuilder().cookieJar(okhttp3.CookieJar.NO_COOKIES).followRedirects(false).followSslRedirects(false).build()
                fun get(url: String) = runCatching {
                    plain.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        require(r.isSuccessful && r.header("Content-Type")?.startsWith("image/") == true)
                        r.peekBody(LIMIT.toLong() + 1).bytes()
                    }
                }.getOrNull()
                get(sharp(src)) ?: get(src) ?: return null
            }
            else -> return null
        }
        require(bytes.size in 1..LIMIT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth in 16..1024 && bounds.outHeight in 16..1024)
        val opts = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 192) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()
}
