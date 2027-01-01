package app.cookies.browser.browser

import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import app.cookies.browser.BrowserController

class CookiesChromeClient(
    private val tab: BrowserTab,
    private val controller: BrowserController,
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView, newProgress: Int) {
        tab.progress = newProgress / 100f
        if (newProgress >= 100) tab.loading = false
    }

    override fun onReceivedTitle(view: WebView, title: String?) {
        if (!title.isNullOrBlank()) {
            tab.title = title
            if (!tab.isPrivate) controller.history.updateTitle(tab.openUrl.ifEmpty { tab.url }, title)
        }
    }

    override fun onReceivedIcon(view: WebView, icon: Bitmap?) { tab.favicon = icon }

    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean =
        controller.openWindow(tab, isUserGesture, resultMsg, isDialog)

    override fun onCloseWindow(window: WebView) { controller.closeTab(tab, byPage = true) }

    override fun onShowCustomView(view: View, callback: CustomViewCallback) { controller.enterFullscreen(view, callback) }

    override fun onHideCustomView() { controller.exitFullscreen() }

    override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: FileChooserParams): Boolean =
        controller.chooseFiles(tab, filePathCallback, fileChooserParams)

    // Camera, microphone and location stay off: sites can't switch them on by asking.
    override fun onPermissionRequest(request: PermissionRequest) {
        val asked = request.resources.orEmpty().toSet()
        // Protected (DRM) video, as Chrome allows by default: films, some music videos, paid streams.
        // It identifies nothing about you beyond what playing the video needs.
        if (asked == setOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) {
            runCatching { request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) }
            return
        }
        request.deny()
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in asked || PermissionRequest.RESOURCE_AUDIO_CAPTURE in asked) {
            controller.showMessage("Blocked a camera or microphone request")
        }
    }

    override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
        callback.invoke(origin, false, false)
    }

    // A clean frame instead of WebView's grey placeholder before videos start.
    override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
}
