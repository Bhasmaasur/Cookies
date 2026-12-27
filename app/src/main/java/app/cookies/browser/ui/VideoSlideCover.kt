package app.cookies.browser.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import app.cookies.browser.BrowserController
import kotlin.math.roundToInt

/**
 * The black around YouTube's video while it's slid down (see VideoSlide): over everything above the video and everything below
 * it. The page shows only through the gap between the two, which is exactly the video, so its buttons work as always.
 */
@Composable
internal fun VideoSlideCover(controller: BrowserController) {
    val slide = controller.videoSlide
    val place = slide.place ?: return
    // Anything else on the screen, another tab or a turned phone: the page is back in its place at once.
    val may = controller.videoMaySlide() && !controller.inPip
    val turned = androidx.compose.ui.platform.LocalConfiguration.current.orientation
    LaunchedEffect(may, turned, controller.currentId) { if (!controller.videoMaySlide() || controller.current?.webView?.let { slide.hasPage(it) } != true) slide.end() }
    val glow = List(6) { i -> animateColorAsState(slide.glow?.let { Color(it[i]) } ?: Color.Black, tween(600), label = "glow") }
    Box(Modifier.fillMaxSize()) {
        Black(controller, Modifier.layout { m, cons ->
            val h = (place.top + slide.offset).roundToInt().coerceIn(0, cons.maxHeight)
            val p = m.measure(Constraints.fixed(cons.maxWidth, h))
            layout(cons.maxWidth, h) { p.place(0, 0) }
        }) {
            // What the page has moved away from is black from the first moment, the rest gets there.
            drawRect(Color.Black, alpha = (slide.part * 2.4f).coerceAtMost(1f))
            drawRect(Color.Black, Offset(0f, slide.pageTop), Size(size.width, slide.offset.coerceAtLeast(0f)))
            light(glow, 0, size.height, slide.part)
        }
        Black(controller, Modifier.layout { m, cons ->
            val top = (place.bottom + slide.offset).roundToInt().coerceIn(0, cons.maxHeight)
            val p = m.measure(Constraints.fixed(cons.maxWidth, cons.maxHeight - top))
            layout(cons.maxWidth, cons.maxHeight) { p.place(0, top) }
        }) {
            drawRect(Color.Black, alpha = (slide.part * 1.15f).coerceAtMost(1f))
            light(glow, 3, 0f, slide.part)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Black(controller: BrowserController, place: Modifier, draw: DrawScope.() -> Unit) = Box(
    place.clipToBounds().drawBehind(draw).pointerInteropFilter { controller.touchOnBlack(it); true }.clearAndSetSemantics { },
)

/** Soft light from the video's edge at [y]: three colours of it ([from] on), each a wide, flat glow that fades to black. */
private fun DrawScope.light(colours: List<State<Color>>, from: Int, y: Float, part: Float) {
    if (part < 0.05f) return
    val r = size.width * 0.42f
    for (i in 0..2) {
        val c by colours[from + i]
        val middle = Offset(size.width * (i + 0.5f) / 3f, y)
        withTransform({ scale(1f, 0.55f, middle) }) {
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.42f), c.copy(alpha = 0.16f), c.copy(alpha = 0f)), middle, r), r, middle, alpha = part)
        }
    }
}
