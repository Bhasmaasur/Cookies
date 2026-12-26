package app.cookies.browser.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue

/**
 * The onion that stands for Tor: a round bulb with a pointed top and a little sprout, its layers
 * showing as rings inside. One color, like the Material icons around it (tinted where it's used).
 */
val OnionIcon: ImageVector by lazy {
    ImageVector.Builder("Onion", 24.dp, 24.dp, 24f, 24f).apply {
        // Skin and layers: the even-odd fill turns every other ring into a gap.
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(12f, 5f)
            curveTo(13f, 7f, 20f, 8.2f, 20f, 14f)
            curveTo(20f, 18.4f, 16.4f, 22f, 12f, 22f)
            curveTo(7.6f, 22f, 4f, 18.4f, 4f, 14f)
            curveTo(4f, 8.2f, 11f, 7f, 12f, 5f)
            close()
            circle(12f, 14.8f, 6f)
            circle(12f, 15.3f, 4.3f)
            circle(12f, 15.8f, 2.4f)
        }
        // The sprout.
        path(fill = SolidColor(Color.Black)) {
            moveTo(12.1f, 4.6f)
            curveTo(12.2f, 2.9f, 13.4f, 1.8f, 15.4f, 1.6f)
            curveTo(15.1f, 3.2f, 13.9f, 4.3f, 12.1f, 4.6f)
            close()
        }
    }.build()
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    val k = 0.5523f * r
    moveTo(cx, cy - r)
    curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
    curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
    curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
    curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
    close()
}
