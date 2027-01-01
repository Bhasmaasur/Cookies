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

# Cookies' own FFmpeg, for this kind of phone.
import os,glob,shutil,subprocess
if os.path.exists('app/src/main/jniLibs/arm64-v8a/libffmpeg.so'):
    subprocess.run('git fetch -q --depth 1 origin phone-check-results && git archive FETCH_HEAD ffmpeg-x86_64/libs | tar x -C /tmp',shell=True,check=True)
    os.makedirs('app/src/main/jniLibs/x86_64',exist_ok=True)
    for f in glob.glob('/tmp/ffmpeg-x86_64/libs/*.so'): shutil.copy(f,'app/src/main/jniLibs/x86_64/')
