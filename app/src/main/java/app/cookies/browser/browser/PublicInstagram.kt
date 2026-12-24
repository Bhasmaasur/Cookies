package app.cookies.browser.browser

import android.net.Uri

/** Cosmetic filter for the floating promotion on already visible public grids and posts.
 * Never navigates, changes links, dismisses login dialogs or requests additional content.
 */
internal object PublicInstagram {
    fun applies(url: String): Boolean {
        val uri = Uri.parse(url)
        return uri.scheme == "https" && uri.host in setOf("www.instagram.com", "instagram.com", "m.instagram.com")
    }

    const val SCRIPT = """
(function () {
  if (window !== window.top || !/^https:\/\/(?:www\.|m\.)?instagram\.com$/.test(location.origin) || window.__cookiesIgPromo) return;
  window.__cookiesIgPromo = true;
  var timer, hidden;
  function review() {
    timer = null;
    if (hidden && (!hidden.node.isConnected || hidden.url !== location.href || hidden.text !== hidden.node.textContent ||
        hidden.node.querySelector('input,form,[role=dialog],textarea'))) {
      if (hidden.value) hidden.node.style.setProperty('display',hidden.value,hidden.priority);
      else hidden.node.style.removeProperty('display');
      hidden = null;
    }
    if (hidden || /^\/(accounts|challenge|direct|oauth|privacy|auth_platform)\//i.test(location.pathname)) return;
    if (!document.querySelector('main a[href*="/p/"] img,main a[href*="/reel/"] img,article img,article video') ||
        document.querySelector('input[type=password],[aria-modal=true]')) return;
    var links = document.querySelectorAll('a[href*="/accounts/emailsignup"],a[href*="/accounts/signup"],button,[role=button]');
    for (var i = 0; i < links.length && i < 120; ++i) {
      var el = links[i];
      if (!/sign up for instagram|instagram पर साइन अप करें/i.test(el.textContent) &&
          !/\/accounts\/(emailsignup|signup)/.test(el.getAttribute('href') || '')) continue;
      for (var n = el, depth = 0; n && n !== document.body && depth < 10; n = n.parentElement, ++depth) {
        if (n.matches('header,nav,article,main,form,[role=dialog],[aria-modal=true]') ||
            n.querySelector('input,textarea,form,video,article,[role=dialog],a[href*="/p/"]')) break;
        var pos = getComputedStyle(n).position;
        if (pos !== 'fixed' && pos !== 'sticky') continue;
        var box = n.getBoundingClientRect();
        if (box.height > 0 && box.height < innerHeight * 0.42 && box.bottom >= innerHeight - 32 &&
            box.width > innerWidth * 0.55 && n.textContent.length < 360) {
          hidden = {node:n, url:location.href, text:n.textContent, value:n.style.display, priority:n.style.getPropertyPriority('display')};
          n.style.setProperty('display','none','important');
          return;
        }
      }
    }
  }
  function schedule() { if (!timer) timer = setTimeout(review, 240); }
  new MutationObserver(schedule).observe(document.documentElement,{childList:true,subtree:true});
  addEventListener('popstate',schedule);
  addEventListener('pageshow',schedule);
  review();
})();
"""
}
