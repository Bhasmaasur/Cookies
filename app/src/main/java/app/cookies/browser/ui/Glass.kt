package app.cookies.browser.ui

import androidx.compose.ui.composed
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp

/**
 * Liquid glass: what is behind a surface is blurred a little, made more vivid, and bent at the rounded
 * edges like light through a lens, with a thin bright rim. It's kept for what floats above a screen
 * (bars, buttons, menus, sheets); what you read lies on plain cards underneath, so it's never behind glass.
 * Drawn by Kyant0's Backdrop (AGSL shaders on Android 13+, blur only on Android 12).
 */

/** What glass surfaces sample: the page for the toolbar, the whole app for menus and the tab switcher. */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** True when the glass look is on in Customize and this phone can draw it. */
val LocalGlassOn = compositionLocalOf { false }

fun glassSupported(): Boolean = isRenderEffectSupported()

fun glassSubtitle(): String = when {
    isRuntimeShaderSupported() -> "Bars, buttons, menus and sheets blur and bend what's behind them"
    isRenderEffectSupported() -> "Bars, buttons, menus and sheets blur what's behind them (the bending edge needs Android 13)"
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
    blur: Dp = 7.dp,
    refraction: Dp = 16.dp,
    bend: Dp = 34.dp,
    shadow: Boolean = true,
    fallbackShadow: Dp = 0.dp,
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val c = Cookies.colors
    if (!(LocalGlassOn.current && backdrop != null && glassSupported())) {
        val base = if (fallbackShadow > 0.dp) this.shadow(fallbackShadow, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f)) else this
        return base.clip(shape).background(fallback).glassEdge(shape)
    }
    val wash = if (tint.isSpecified) tint else glassTint()
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blur.toPx())
                lens(refraction.toPx(), bend.toPx())
            },
            highlight = { Highlight(width = 0.9.dp, blurRadius = 0.6.dp, alpha = if (c.isDark) 0.75f else 1f) },
            shadow = if (shadow) {
                { Shadow(radius = 22.dp, color = Color.Black.copy(alpha = if (c.isDark) 0.42f else 0.13f)) }
            } else null,
            innerShadow = { InnerShadow(radius = 5.dp, color = if (c.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.65f)) },
            onDrawSurface = { drawRect(wash) },
        )
        .clip(shape)
}

/** The milk in the glass: enough of it that text stays easy to read, whatever is behind. */
@Composable
fun glassTint(more: Float = 0f): Color {
    val c = Cookies.colors
    return if (c.isDark) lerpColor(c.surface, Color.White, 0.03f).copy(alpha = 0.50f + more) else lerpColor(c.surface, Color.White, 0.6f).copy(alpha = 0.54f + more)
}

/** A hairline of light around a floating shape: on any phone, glass or not. */
@Composable
fun Modifier.glassEdge(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val dark = Cookies.colors.isDark
    val rim = androidx.compose.ui.graphics.Brush.linearGradient(
        if (dark) listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.18f))
        else listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.06f), Color.White.copy(alpha = 0.8f)),
    )
    return this.border(0.8.dp, rim, shape)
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
 * What lies on a screen rather than floats over it: a card, a field, a chip. Plain [base], no shine: the
 * glass is for what's above, and what you read shouldn't compete with it.
 */
@Composable
fun Modifier.glassSurface(shape: androidx.compose.ui.graphics.Shape, base: Color, @Suppress("UNUSED_PARAMETER") alpha: Float = 1f): Modifier =
    this.clip(shape).background(base)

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

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/**
 * Menus and dialogs open in their own window, where there's nothing of the app to sample, so
 * their glass is a see-through tint of [base] with a bright rim: the app shows through softly.
 */
@Composable
fun glassPopupColor(base: Color): Color =
    if (!LocalGlassOn.current) base else base.copy(alpha = if (blurBehindAvailable()) (if (Cookies.colors.isDark) 0.74f else 0.78f) else 0.97f)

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
fun Modifier.blurBehind(radius: Dp = 26.dp, there: (() -> Float)? = null): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { radius.roundToPx() }
    val glassOn = LocalGlassOn.current
    val reduce = Cookies.reduceMotion
    val now by androidx.compose.runtime.rememberUpdatedState(there)
    androidx.compose.runtime.LaunchedEffect(view, px, glassOn) {
        if (!glassOn || android.os.Build.VERSION.SDK_INT < 31) return@LaunchedEffect
        // It comes into focus and goes out of it, in steps: each is a call to the phone's window manager.
        suspend fun show(part: Float) { runCatching { applyBlurBehind(view, (px * part).toInt()) } }
        if (now == null) {
            if (!reduce) for (i in 1 until BLUR_STEPS) { show(i / BLUR_STEPS.toFloat()); kotlinx.coroutines.delay(24L) }
            show(1f)
        } else androidx.compose.runtime.snapshotFlow { kotlin.math.round((now?.invoke() ?: 1f).coerceIn(0f, 1f) * BLUR_STEPS) / BLUR_STEPS }.collect { show(it) }
    }
    this
}

private const val BLUR_STEPS = 8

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
