# Only for the test phone: it runs x86_64 apps, and its pages can be looked into.
def ed(p,*prs):
    s=open(p).read()
    for a,b in prs:
        assert a in s,(p,a[:90]); s=s.replace(a,b)
    open(p,'w').write(s)
S='app/src/main/java/app/cookies/browser/'
ed('app/build.gradle.kts',('listOf("arm64-v8a", "armeabi-v7a")','listOf("x86_64")'))
ed(S+'CookiesApp.kt',('if (BuildConfig.DEBUG) WebView.setWeb','WebView.setWeb'))
p=S+'browser/CookiesWebViewClient.kt'
T='android.util.Log.w("CkTrace", '
ed(p,
 ('''        val uri = request.url
        if (request.isForMainFrame && tab.popupCheck''','''        val uri = request.url
        '''+T+'''"override $uri main=${request.isForMainFrame} gesture=${request.hasGesture()} redirect=${request.isRedirect}")
        if (request.isForMainFrame && tab.popupCheck'''),
 ('    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {\n','    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {\n        '+T+'"started $url")\n'),
 ('    override fun onPageFinished(view: WebView, url: String) {\n','    override fun onPageFinished(view: WebView, url: String) {\n        '+T+'"finished $url tab=${tab.url}")\n'),
 ('    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {\n','    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {\n        '+T+'"visited $url")\n'),
 ('        if (!request.isForMainFrame) return\n        pageFailed(','        if (!request.isForMainFrame) return\n        '+T+'"failed ${request.url} ${error.description}")\n        pageFailed('),
)

p=S+'shields/ShieldsManager.kt'
ed(p,
 ('    private suspend fun loadEngine() {\n        val e = FilterEngine()\n','    private suspend fun loadEngine() {\n        val t0 = android.os.SystemClock.uptimeMillis(); val c0 = android.os.SystemClock.currentThreadTimeMillis()\n        val e = FilterEngine()\n'),
 ('        e.freeze()\n        engine = e\n','        e.freeze()\n        engine = e\n        '+T+'"engine ms=${android.os.SystemClock.uptimeMillis() - t0} cpu=${android.os.SystemClock.currentThreadTimeMillis() - c0} network=${e.networkRules} cosmetic=${e.cosmeticRules} generic=${e.genericSelectorCount()} high=${e.highGenericCss("example.com").length} lists=${activeLists().size}")\n'),
 ('        var ok = true\n        var changed = 0\n','        var ok = true\n        var changed = 0\n        val t0 = android.os.SystemClock.uptimeMillis(); val b0 = android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid())\n        '+T+'"update starts only=$only")\n'),
 ('                    if (result.getOrNull() == true) changed++\n','                    if (result.getOrNull() == true) changed++\n                    '+T+'"list $name ${result.exceptionOrNull() ?: result.getOrNull()} size=${File(dir, name).length()}")\n'),
 ('            withContext(NonCancellable + Dispatchers.Main) { updating = false }\n','            withContext(NonCancellable + Dispatchers.Main) { updating = false }\n            '+T+'"update done ok=$ok changed=$changed ms=${android.os.SystemClock.uptimeMillis() - t0} received=${android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid()) - b0}")\n'),
)
