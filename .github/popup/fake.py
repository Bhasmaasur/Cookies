# Only for the test phone: it runs x86_64 apps. With "fake", Google's stand-in for Google Play, steered from outside.
import sys
p='app/build.gradle.kts'; s=open(p).read(); a='listOf("arm64-v8a", "armeabi-v7a")'; assert a in s
open(p,'w').write(s.replace(a,'listOf("x86_64")'))
if sys.argv[1]=='fake':
    p='app/src/play/java/app/cookies/browser/updates/PlayUpdates.kt'; s=open(p).read()
    a='var manager: (Context) -> AppUpdateManager = AppUpdateManagerFactory::create'; assert a in s
    s=s.replace(a,'var manager: (Context) -> AppUpdateManager = ::standIn').replace('import com.google.android.play.core.appupdate.AppUpdateManagerFactory\n','')
    s+='''
private var made: com.google.android.play.core.appupdate.testing.FakeAppUpdateManager? = null
private fun standIn(c: Context): AppUpdateManager = made ?: com.google.android.play.core.appupdate.testing.FakeAppUpdateManager(c.applicationContext).also { p ->
    made = p
    c.applicationContext.registerReceiver(object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: android.content.Intent) {
            when (i.getStringExtra("do")) {
                "offer" -> p.setUpdateAvailable(i.getIntExtra("code", 9999), AppUpdateType.FLEXIBLE)
                "accept" -> p.userAcceptsUpdate()
                "refuse" -> p.userRejectsUpdate()
                "start" -> p.downloadStarts()
                "complete" -> p.downloadCompletes()
                "fail" -> p.downloadFails()
            }
            android.util.Log.w("CkPlay", "${i.getStringExtra("do")}: popup=${p.isConfirmationDialogVisible} restarting=${p.isInstallSplashScreenVisible}")
        }
    }, android.content.IntentFilter("test.play"), Context.RECEIVER_EXPORTED)
}
'''
    open(p,'w').write(s)
