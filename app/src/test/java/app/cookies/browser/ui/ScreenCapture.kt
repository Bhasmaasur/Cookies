package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario

/** The window as a phone's graphics draw it (Robolectric's, in "native" mode). */
internal fun android.app.Activity.picture(): Bitmap = window.decorView.picture()

internal fun android.view.View.picture(): Bitmap {
    val v = this
    val node = android.graphics.RenderNode("p").apply { setPosition(0, 0, v.width, v.height) }
    v.draw(node.beginRecording()); node.endRecording()
    val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1,
        android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
    val r = android.graphics.HardwareRenderer()
    r.setSurface(reader.surface); r.setContentRoot(node)
    r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
    val bmp = reader.acquireNextImage().use { image ->
        val p = image.planes[0]
        Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(p.buffer) }
    }
    r.destroy(); reader.close()
    return bmp
}

internal fun <A : android.app.Activity> ActivityScenario<A>.saveScreen(name: String) = onActivity { a ->
    val bmp = a.picture()
    java.io.File("build/pictures").mkdirs()
    java.io.FileOutputStream("build/pictures/$name.png").use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
