package app.cookies.browser.browser

import android.content.pm.ApplicationInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class EngineFilesTest {
    @After fun tidy() { EngineFiles.begun = false }

    @Test fun theEnginesPackagesInThePhonesOrder() {
        val engine = ApplicationInfo().apply {
            sourceDir = "/data/app/webview/base.apk"
            splitSourceDirs = arrayOf("/data/app/webview/split_config.en.apk")
            sharedLibraryFiles = arrayOf("/system/framework/some.jar", "/data/app/trichrome/library.apk", "/data/app/webview/base.apk")
        }
        assertEquals(listOf("/data/app/webview/base.apk", "/data/app/webview/split_config.en.apk", "/data/app/trichrome/library.apk"), EngineFiles.paths(engine))
        assertEquals(listOf("/system/app/webview.apk"), EngineFiles.paths(ApplicationInfo().apply { sourceDir = "/system/app/webview.apk" }))
    }

    @Test fun aPhoneWithoutAnEngineIsLeftAlone() {
        val app = RuntimeEnvironment.getApplication()
        val before = app.applicationInfo.sharedLibraryFiles?.toList()
        EngineFiles.giveBack(app)
        EngineFiles.begun = true
        EngineFiles.giveBack(app)
        assertEquals(before, app.applicationInfo.sharedLibraryFiles?.toList())
    }
}
