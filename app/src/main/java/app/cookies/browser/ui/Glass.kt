package app.cookies.browser.ui

import androidx.compose.ui.composed
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cookies.browser.ui.theme.Cookies
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.shadow.Shadow

/**
 * Liquid glass, the way iOS 26 draws it: what is behind a surface is blurred, made more vivid,
 * and bent at the rounded edges like light through a lens, with a thin bright rim.
 * Drawn by Kyant0's Backdrop (AGSL shaders on Android 13+, blur only on Android 12).
 */

/** What glass surfaces sample: the page for the toolbar, the whole app for menus and the tab switcher. */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** True when the glass look is on in Customize and this phone can draw it. */
val LocalGlassOn = compositionLocalOf { false }

fun glassSupported(): Boolean = isRenderEffectSupported()

fun glassSubtitle(): String = when {
    isRuntimeShaderSupported() -> "See-through toolbar, menu and tab switcher that blur and bend what's behind them"
    isRenderEffectSupported() -> "See-through, blurred toolbar, menu and tab switcher (the light-bending edge needs Android 13)"
    else -> "Needs Android 12 or newer. On this phone, Cookies keeps its solid look."
}

/** True when glass should be drawn here: on, supported, and something to sample. */
@Composable
fun glassActive(): Boolean = LocalGlassOn.current && LocalGlassBackdrop.current != null && glassSupported()

/**
 * A glass surface in [shape]; without glass, the usual solid [fallback] colour.
 * [tint] washes the glass so text on it stays readable.
 */
@Composable
fun Modifier.glass(
    shape: CornerBasedShape,
    fallback: Color,
    tint: Color = Color.Unspecified,
    blur: Dp = 10.dp,
    refraction: Dp = 14.dp,
    bend: Dp = 26.dp,
    shadow: Boolean = true,
    fallbackShadow: Dp = 0.dp,
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    if (!(LocalGlassOn.current && backdrop != null && glassSupported())) {
        val base = if (fallbackShadow > 0.dp) this.shadow(fallbackShadow, shape) else this
        return base.clip(shape).background(fallback)
    }
    val c = Cookies.colors
    val wash = if (tint.isSpecified) tint else c.background.copy(alpha = if (c.isDark) 0.42f else 0.5f)
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blur.toPx())
                lens(refraction.toPx(), bend.toPx())
            },
            highlight = { Highlight.Default.copy(alpha = if (c.isDark) 0.6f else 0.9f) },
            shadow = if (shadow) {
                { Shadow(radius = 18.dp, color = Color.Black.copy(alpha = if (c.isDark) 0.35f else 0.12f)) }
            } else null,
            onDrawSurface = { drawRect(wash) },
        )
        .clip(shape)
}

/** A full-screen frosted layer (no edge bending): the app behind, blurred and washed. */
@Composable
fun Modifier.frosted(fallback: Color, wash: Color, blur: Dp = 28.dp): Modifier {
    val backdrop = LocalGlassBackdrop.current
    if (!(LocalGlassOn.current && backdrop != null && glassSupported())) return this.background(fallback)
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { androidx.compose.ui.graphics.RectangleShape },
        effects = {
            vibrancy()
            blur(blur.toPx())
        },
        highlight = null,
        shadow = null,
        onDrawSurface = { drawRect(wash) },
    )
}

/**
 * The glass finish for buttons, fields, cards and controls that sit on a screen rather than over
 * it: a see-through tint of [base], a soft sheen from the top, and a bright rim that fades down the
 * edge, the way light catches the top of a glass button. It is plain Compose drawing (no shaders and
 * no layers), so it is cheap enough for every control and can never fail on any phone.
 * With liquid glass off, it is the usual solid [base].
 */
@Composable
fun Modifier.glassSurface(shape: androidx.compose.ui.graphics.Shape, base: Color, alpha: Float = 0.72f): Modifier {
    if (!LocalGlassOn.current) return this.clip(shape).background(base)
    val c = Cookies.colors
    val dark = c.isDark
    val sheen = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.45f), Color.White.copy(alpha = if (dark) 0.02f else 0.08f)),
    )
    val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
        if (dark) listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.12f))
        else listOf(Color.White, Color.White.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.07f)),
    )
    return this
        .clip(shape)
        .background(base.copy(alpha = base.alpha * alpha))
        .background(sheen)
        .border(1.dp, rim, shape)
}

/** Just the bright glass rim, for surfaces that already have their own see-through colour. */
@Composable
fun Modifier.glassRim(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val dark = Cookies.colors.isDark
    val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
        if (dark) listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.04f))
        else listOf(Color.White, Color.White.copy(alpha = 0.2f)),
    )
    return this.border(1.dp, rim, shape)
}

/**
 * The glass panel behind the status bar and toolbar (or the navigation bar) over a web page: a
 * see-through tint with a soft sheen and a bright edge where it meets the page. It is drawn as a
 * plain colour wash, never a capture of the page, so web pages always draw straight to the screen.
 */
@Composable
fun Modifier.glassBar(atTop: Boolean): Modifier {
    val c = Cookies.colors
    val dark = c.isDark
    val base = if (dark) lerpColor(c.background, Color.White, 0.11f) else c.background
    val wash = androidx.compose.ui.graphics.Brush.verticalGradient(
        if (atTop) listOf(base.copy(alpha = if (dark) 0.80f else 0.82f), base.copy(alpha = if (dark) 0.66f else 0.72f))
        else listOf(base.copy(alpha = if (dark) 0.62f else 0.70f), base.copy(alpha = if (dark) 0.80f else 0.84f)),
    )
    val sheen = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.08f else 0.30f), Color.Transparent),
    )
    val rim = Color.White.copy(alpha = if (dark) 0.14f else 0.7f)
    val shade = Color.Black.copy(alpha = if (dark) 0.35f else 0.06f)
    return this
        .background(wash)
        .background(sheen)
        .drawWithContent {
            drawContent()
            val y = if (atTop) size.height - 1.dp.toPx() else 0f
            drawRect(rim, topLeft = androidx.compose.ui.geometry.Offset(0f, y), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            val sy = if (atTop) size.height else -2.dp.toPx()
            drawRect(shade, topLeft = androidx.compose.ui.geometry.Offset(0f, sy), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
        }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/**
 * Menus and dialogs open in their own window, where there's nothing of the app to sample, so
 * their glass is a see-through tint of [base] with a bright rim: the app shows through softly.
 */
@Composable
fun glassPopupColor(base: Color): Color =
    if (!LocalGlassOn.current) base else base.copy(alpha = if (blurBehindAvailable()) (if (Cookies.colors.isDark) 0.8f else 0.86f) else 0.95f)

/** The bright glass rim for a menu or dialog; null (no rim) with glass off. */
@Composable
fun glassBorder(): androidx.compose.foundation.BorderStroke? {
    if (!LocalGlassOn.current) return null
    val dark = Cookies.colors.isDark
    return androidx.compose.foundation.BorderStroke(
        1.dp,
        androidx.compose.ui.graphics.Brush.verticalGradient(
            if (dark) listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.14f))
            else listOf(Color.White, Color.White.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.08f)),
        ),
    )
}

/** The rim as a modifier, for dialogs (which take no border of their own). */
@Composable
fun Modifier.glassDialog(): Modifier {
    val b = glassBorder() ?: return this
    return this.blurBehind().border(b, androidx.compose.material3.MaterialTheme.shapes.extraLarge)
}

/** Whether the phone can blur what's behind a window (Android 12+, and not turned off, e.g. by battery saver). */
@Composable
fun blurBehindAvailable(): Boolean {
    if (android.os.Build.VERSION.SDK_INT < 31) return false
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(ctx) {
        runCatching { ctx.getSystemService(android.view.WindowManager::class.java).isCrossWindowBlurEnabled }.getOrDefault(false)
    }
}

/**
 * Blurs everything behind the sheet, dialog or menu this sits in, so a busy web page can't show
 * through and make its text hard to read. Must be applied inside that window's own content.
 */
fun Modifier.blurBehind(radius: Dp = 22.dp): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { radius.roundToPx() }
    val glassOn = LocalGlassOn.current
    androidx.compose.runtime.DisposableEffect(view, px, glassOn) {
        if (glassOn && android.os.Build.VERSION.SDK_INT >= 31) runCatching { applyBlurBehind(view, px) }
        onDispose { }
    }
    this
}

@androidx.annotation.RequiresApi(31)
private fun applyBlurBehind(view: android.view.View, px: Int) {
    val wm = view.context.getSystemService(android.view.WindowManager::class.java) ?: return
    if (!wm.isCrossWindowBlurEnabled) return
    // A dialog has its own Window; a bottom sheet or popup is a view added straight to the window manager.
    var p: android.view.ViewParent? = view.parent
    while (p != null && p !is androidx.compose.ui.window.DialogWindowProvider) p = p.parent
    val window = (p as? androidx.compose.ui.window.DialogWindowProvider)?.window
    if (window != null) {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply { blurBehindRadius = px }
        return
    }
    val root = view.rootView
    val lp = root.layoutParams as? android.view.WindowManager.LayoutParams ?: return
    if (lp.flags and android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND != 0 && lp.blurBehindRadius == px) return
    lp.flags = lp.flags or android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND
    lp.blurBehindRadius = px
    wm.updateViewLayout(root, lp)
}

/**
 * A see-through menu can't have a drop shadow: the shadow shows through it as a darker frame
 * around a lighter middle. Solid menus keep theirs.
 */
@Composable
fun glassMenuShadow(): Dp = if (LocalGlassOn.current) 0.dp else 3.dp
