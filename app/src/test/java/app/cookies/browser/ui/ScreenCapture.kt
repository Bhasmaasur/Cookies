package app.cookies.browser.ui

import androidx.test.core.app.ActivityScenario
import app.cookies.browser.MainActivity

internal fun ActivityScenario<MainActivity>.saveScreen(name: String) = onActivity { a ->
    val v = a.window.decorView
    val node = android.graphics.RenderNode("p").apply { setPosition(0, 0, v.width, v.height) }
    v.draw(node.beginRecording()); node.endRecording()
    val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1,
        android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
    val r = android.graphics.HardwareRenderer()
    r.setSurface(reader.surface); r.setContentRoot(node)
    r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
    reader.acquireNextImage()?.use { image ->
        val p = image.planes[0]
        val bmp = android.graphics.Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        java.io.File("build/pictures").mkdirs()
        java.io.FileOutputStream("build/pictures/$name.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    r.destroy(); reader.close()
}
