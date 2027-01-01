# Only for the test phone: an ARM app can't run on it, its pages can be looked into, and what the app does to a page is noted.
import re
def ed(p,*prs):
    s=open(p).read()
    for a,b in prs:
        assert a in s,(p,a[:90]); s=s.replace(a,b)
    open(p,'w').write(s)
S='app/src/main/java/app/cookies/browser/'
ed('app/build.gradle.kts',('listOf("arm64-v8a", "armeabi-v7a")','listOf("x86_64")'))
ed(S+'CookiesApp.kt',('if (BuildConfig.DEBUG) WebView.setWeb','WebView.setWeb'))
ed(S+'browser/CookiesWebViewClient.kt',
 ('''        val uri = request.url
        if (request.isForMainFrame && tab.popupCheck''','''        val uri = request.url
        android.util.Log.w("CkTrace", "override>> $uri main=${request.isForMainFrame} gesture=${request.hasGesture()} redirect=${request.isRedirect} head=${request.requestHeaders}")
        if (request.isForMainFrame && tab.popupCheck'''),
 ('''    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
''','''    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        android.util.Log.w("CkTrace", "onPageStarted $url")
'''))
p=S+'browser/WebViewFactory.kt'; s=open(p).read()
s=s.replace('WebViewCompat.addDocumentStartJavaScript(','traced("add", wv); WebViewCompat.addDocumentStartJavaScript(') if False else s
s=s.replace('WebViewCompat.addDocumentStartJavaScript(wv,','WebViewCompat.addDocumentStartJavaScript(wv.also { android.util.Log.w("CkTrace", "add script", Throwable()) },')
s=s.replace('it.remove() } }\n        tab.frameScripts.clear()','android.util.Log.w("CkTrace", "remove frame script", Throwable()); it.remove() } }\n        tab.frameScripts.clear()')
s=s.replace('tab.siteScripts.remove(it)?.remove()','android.util.Log.w("CkTrace", "remove site script", Throwable()); tab.siteScripts.remove(it)?.remove()')
open(p,'w').write(s)
import subprocess
for f in subprocess.run(['grep','-rl','stopLoading()',S],capture_output=True,text=True).stdout.split():
    t=open(f).read(); t=re.sub(r'(\w+(?:\.webView)?\??)\.stopLoading\(\)',r'\1.also { android.util.Log.w("CkTrace", "stopLoading", Throwable()) }\1.stopLoading()' if False else r'\g<0>.also { android.util.Log.w("CkTrace", "stopped loading") }',t); open(f,'w').write(t)
