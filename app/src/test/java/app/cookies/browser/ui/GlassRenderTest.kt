package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.cookies.browser.ui.theme.CookiesTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the same glass layout the browser uses, on real Android graphics, to catch crashes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class GlassRenderTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private var draws = 0
    private var hw = false

    @Test fun drawsGlassLayout() = draw(true)

    /** The glass shaders compile and take every value Cookies gives them (with "eval" stubbed for Robolectric). */
    @Test fun shadersCompile() {
        com.kyant.backdrop.stubShaderEvalForTests = true
        try {
            val lens = com.kyant.backdrop.RuntimeShader(com.kyant.backdrop.internal.RoundedRectRefractionShaderString)
            lens.setFloatUniform("size", 300f, 60f)
            lens.setFloatUniform("offset", 0f, 0f)
            lens.setFloatUniform("cornerRadii", floatArrayOf(30f, 30f, 30f, 30f))
            lens.setFloatUniform("refractionHeight", 40f)
            lens.setFloatUniform("refractionAmount", 70f)
            lens.setFloatUniform("depthEffect", 0f)
            com.kyant.backdrop.RuntimeShader(com.kyant.backdrop.internal.RoundedRectRefractionWithDispersionShaderString)
            // The highlight shaders use layout(color), which real Android 13+ has and Robolectric does not.
        } finally {
            com.kyant.backdrop.stubShaderEvalForTests = false
        }
    }

    @Test fun drawsSolidLayout() = draw(false)

    /** Draws the window with Android's real GPU pipeline (HardwareRenderer), as a phone does, and saves a picture. */
    private fun render(glassOn: Boolean, pass: Int) {
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val w = v.width.coerceAtLeast(1)
            val h = v.height.coerceAtLeast(1)
            val node = android.graphics.RenderNode("test").apply { setPosition(0, 0, w, h) }
            val canvas = node.beginRecording()
            v.draw(canvas)
            node.endRecording()
            val reader = android.media.ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 1,
                android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
            val renderer = android.graphics.HardwareRenderer()
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            val image = reader.acquireNextImage()
            if (image != null && pass == 2) {
                val plane = image.planes[0]
                val bmp = android.graphics.Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, android.graphics.Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(plane.buffer)
                java.io.File("/tmp/glass-test").mkdirs()
                java.io.FileOutputStream("/tmp/glass-test/glass-$glassOn.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
            image?.close()
            renderer.destroy()
            reader.close()
        }
        rule.waitForIdle()
    }

    private fun draw(glassOn: Boolean) {
        // Robolectric's graphics can't run AGSL shader effects, so the lens is left out of this
        // drawing test; shadersCompile() below checks the shaders themselves.
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        rule.setContent {
            CookiesTheme(dark = false, accent = app.cookies.browser.ui.theme.Accent.entries.first(), serifHeadings = true, reduceMotion = false) {
                val app = rememberLayerBackdrop()
                val page = rememberLayerBackdrop()
                CompositionLocalProvider(LocalGlassOn provides glassOn) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().layerBackdrop(app)) {
                            Box(Modifier.fillMaxSize().layerBackdrop(page).background(Brush.verticalGradient(listOf(Color.Red, Color.Blue)))) {
                                Text("Page content", Modifier.align(Alignment.Center))
                            }
                            CompositionLocalProvider(LocalGlassBackdrop provides page) {
                                Column(Modifier.align(Alignment.BottomCenter)) {
                                    Box(Modifier.fillMaxWidth().height(60.dp).glass(RoundedCornerShape(30.dp), fallback = Color.White, fallbackShadow = 10.dp)
                                        .drawWithContent { draws++; hw = drawContext.canvas.nativeCanvas.isHardwareAccelerated; drawContent() })
                                    Box(Modifier.size(120.dp, 40.dp).glass(RoundedCornerShape(50), fallback = Color.Black, tint = Color.Black.copy(alpha = 0.6f)))
                                    MediaPill(label = "Save media", visible = true, onClick = {}, modifier = Modifier)
                                    // The real toolbar, floating, as the browser draws it.
                                    BottomBarContent(
                                        BarState(home = false, host = "example.com", secure = true, blocked = 12, shieldsOn = true,
                                            loading = false, tabCount = 3, tor = true),
                                        onAddress = {}, onShields = {}, onReload = {}, onTabs = {}, onMenu = {}, floating = true,
                                    )
                                }
                            }
                        }
                        CompositionLocalProvider(LocalGlassBackdrop provides app) {
                            Box(Modifier.size(200.dp, 300.dp).align(Alignment.TopEnd).glass(RoundedCornerShape(22.dp), fallback = Color.White, blur = 14.dp))
                            Box(Modifier.size(150.dp).align(Alignment.CenterStart).frosted(fallback = Color.White, wash = Color.White.copy(alpha = 0.6f)))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        repeat(3) { render(glassOn, it) }
        println("drawn glass=$glassOn draws=$draws hardware=$hw")
        org.junit.Assert.assertTrue("the toolbar was never drawn", draws > 0)
    }
}
