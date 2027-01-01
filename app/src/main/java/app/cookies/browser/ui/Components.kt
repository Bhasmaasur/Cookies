package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.tappableElementIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.UiMessage
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

/**
 * The app's mark: the cookie of the icon in use, on its own, its glass catching the light. With
 * [breathing], a warm glow behind it swells and settles. With a [color], just the cookie's silhouette
 * in that colour (for muted or tinted uses).
 */
@Composable
fun CookieMark(size: Dp, modifier: Modifier = Modifier, breathing: Boolean = false, color: Color = Color.Unspecified) {
    val style = LocalCookieIcon.current
    if (color != Color.Unspecified) {
        val shapes = remember { CookieShape.build() }
        Canvas(modifier.size(size)) {
            val k = this.size.minDimension / (CookieShape.RADIUS * 2f)
            scale(k, k, pivot = Offset.Zero) { translate(CookieShape.RADIUS, CookieShape.RADIUS) { drawPath(shapes.silhouette, color) } }
        }
        return
    }
    val art = style.cookie
    val dark = Cookies.colors.isDark
    if (art == null || style.needsTile && !dark && size < 40.dp) { CookieTile(style, size, modifier); return }
    // At night Sky's white cookie is the moon.
    val moon = breathing && dark && style.look?.scene == app.cookies.browser.ui.theme.Scene.SKY
    val glow = breath(breathing)
    val warm = Cookies.colors.accent
    val picture = androidx.compose.ui.graphics.ImageBitmap.imageResource(art)
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val middle = Offset(s / 2, s / 2)
        // Read here, not above: the glow only has this drawn again.
        val g = glow.floatValue
        if (moon) for ((far, much) in MOONLIGHT) drawCircle(warm.copy(alpha = much), radius = s * far, center = middle)
        if (g > 0f) drawCircle(Brush.radialGradient(listOf(warm.copy(alpha = g), Color.Transparent), center = middle, radius = s * 0.95f), radius = s * 0.95f, center = middle)
        // The cookie is 752 of its drawing's 1536 across; its shadow lies around it.
        val whole = (s * 1536f / 752f).toInt()
        drawImage(
            picture, dstOffset = androidx.compose.ui.unit.IntOffset(((s - whole) / 2).toInt(), ((s - whole) / 2).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(whole, whole), filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        )
    }
}

/**
 * How strong the glow behind the cookie is: it swells and settles [BREATHS] times and then rests. (It went on for as long
 * as the home page was open, and had the whole screen drawn again at every frame, its glass too: that kept the phone busy
 * and warm while nobody touched it.) It changes in steps no eye can tell apart, so a fast screen isn't drawn more often.
 */
@Composable
private fun breath(on: Boolean): androidx.compose.runtime.FloatState {
    val still = Cookies.reduceMotion
    val strength = remember { androidx.compose.runtime.mutableFloatStateOf(if (!on) 0f else if (still) RESTING_GLOW else GLOW_LOW) }
    androidx.compose.runtime.LaunchedEffect(on, still) {
        if (!on) { strength.floatValue = 0f; return@LaunchedEffect }
        if (!still && coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor != 0f) {
            val began = androidx.compose.animation.core.withInfiniteAnimationFrameMillis { it }
            while (true) strength.floatValue = androidx.compose.animation.core.withInfiniteAnimationFrameMillis { glowAt(it - began) } ?: break
        }
        strength.floatValue = RESTING_GLOW
    }
    return strength
}

/** The glow [ms] after it began: up and down, and then to where it rests. Null once it's there. */
internal fun glowAt(ms: Long): Float? {
    val part = (ms / HALF_A_BREATH).toInt()
    val (from, to) = when {
        part == BREATHS * 2 -> GLOW_LOW to RESTING_GLOW
        part > BREATHS * 2 -> return null
        part % 2 == 0 -> GLOW_LOW to GLOW_HIGH
        else -> GLOW_HIGH to GLOW_LOW
    }
    val way = FastOutSlowInEasing.transform((ms % HALF_A_BREATH) / HALF_A_BREATH.toFloat())
    return kotlin.math.round((from + (to - from) * way) * 200f) / 200f
}

/** The rings of light round the moon: how far each reaches, and how much of it there is. */
private val MOONLIGHT = listOf(1.02f to 0.055f, 0.76f to 0.085f)

private const val BREATHS = 2
private const val HALF_A_BREATH = 2600L
private const val GLOW_LOW = 0.20f
private const val GLOW_HIGH = 0.42f
private const val RESTING_GLOW = 0.30f

/** The first icon: a black tile with a white cookie. */
@Composable
internal fun OriginalTile(size: Dp, modifier: Modifier = Modifier) {
    val dark = Cookies.colors.isDark
    val shapes = remember { CookieShape.build() }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val corner = androidx.compose.ui.geometry.CornerRadius(s * 0.27f, s * 0.27f)
        drawRoundRect(LogoBlack, cornerRadius = corner)
        // A faint rim so the tile still reads on black.
        if (dark) drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = corner, style = androidx.compose.ui.graphics.drawscope.Stroke(width = s * 0.025f))
        val inner = s * 0.64f
        val k = inner / (CookieShape.RADIUS * 2f)
        translate((s - inner) / 2f, (s - inner) / 2f) { scale(k, k, pivot = Offset.Zero) { translate(CookieShape.RADIUS, CookieShape.RADIUS) { drawPath(shapes.silhouette, Color.White) } } }
    }
}

private val LogoBlack = Color(0xFF000000)


/** The cookie's geometry, centred on 0,0 (the same shape as the launcher icon). */
private object CookieShape {
    private const val K = 1.28f
    const val RADIUS = 21f * K
    // Bites: angle in degrees (0 = right, clockwise), distance from centre, radius.
    private val bites = listOf(Triple(-45f, 24.5f * K, 8f * K), Triple(-18f, 23.5f * K, 5f * K), Triple(-72f, 23.5f * K, 5f * K))
    private val chips = listOf(
        Triple(-9f, -9f, 2.9f), Triple(3f, -12f, 2.4f), Triple(-12f, 5f, 3f), Triple(4f, 7f, 3.2f),
        Triple(12f, 1f, 2.4f), Triple(-2f, -1f, 2.2f), Triple(-3f, 14f, 2.5f),
    ).map { (x, y, r) -> Triple(x * K, y * K, r * K) }

    class Shapes(val outline: Path, val chips: Path, val silhouette: Path)

    private fun radiusAt(th: Double): Double {
        val ux = cos(th); val uy = sin(th)
        var r = RADIUS.toDouble()
        for ((a, d, rb) in bites) {
            val px = d * cos(Math.toRadians(a.toDouble())); val py = d * sin(Math.toRadians(a.toDouble()))
            val pu = px * ux + py * uy
            val q = px * px + py * py - pu * pu
            if (pu > 0 && q < rb * rb) r = minOf(r, pu - sqrt(rb * rb - q))
        }
        return r
    }

    fun build(): Shapes {
        val outline = Path()
        val n = 240
        for (i in 0 until n) {
            val th = 2 * Math.PI * i / n
            val r = radiusAt(th)
            val x = (r * cos(th)).toFloat(); val y = (r * sin(th)).toFloat()
            if (i == 0) outline.moveTo(x, y) else outline.lineTo(x, y)
        }
        outline.close()
        val chipPath = Path()
        chips.forEach { (x, y, r) -> chipPath.addOval(Rect(x - r, y - r, x + r, y + r)) }
        val silhouette = Path().apply {
            addPath(outline)
            addPath(chipPath)
            fillType = PathFillType.EvenOdd
        }
        return Shapes(outline, chipPath, silhouette)
    }
}

/** Hands out the order rows appear in, for one screen, menu or sheet (see [appearIn]). */
class Stagger {
    private var n = 0
    private val opened = android.os.SystemClock.uptimeMillis()
    fun next() = n++
    /** Rows drawn well after opening (scrolled into view in a long list) just appear. */
    val opening: Boolean get() = android.os.SystemClock.uptimeMillis() - opened < OPENING_MS

    companion object { const val OPENING_MS = 700L }
}

/** The [Stagger] of the screen, menu or sheet being drawn; null where rows simply appear. */
val LocalStagger = androidx.compose.runtime.compositionLocalOf<Stagger?> { null }

/** Gives [content] its own cascade: its rows rise in one after another when it opens. */
@Composable
fun StaggerScope(key: Any?, content: @Composable () -> Unit) {
    val stagger = remember(key) { Stagger() }
    androidx.compose.runtime.CompositionLocalProvider(LocalStagger provides stagger, content = content)
}

/**
 * Rows rise and fade in one after another when a screen, menu or sheet opens (a cascade of
 * [STAGGER_STEP_MS] per row, the first dozen at most). Rows drawn later (scrolled into view) just
 * appear. Off with Reduce motion.
 */
@Composable
fun Modifier.appearIn(): Modifier {
    val stagger = LocalStagger.current ?: return this
    if (Cookies.reduceMotion) return this
    val order = remember { stagger.next() }
    val shown = remember { androidx.compose.animation.core.Animatable(if (stagger.opening) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(minOf(order, 12) * STAGGER_STEP_MS)
        shown.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f))
    }
    return this.graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1f - shown.value) * 14.dp.toPx()
    }
}

const val STAGGER_STEP_MS = 22L

/** How far a whole-width row presses in: less than a button, so the row doesn't seem to shrink. */
const val ROW_PRESS = 0.985f

/**
 * Every tap in the app goes through here: the surface presses in a little and springs back, the
 * ripple shows, and the phone gives a light tap (Customize → Haptic feedback; [buzz] says which
 * kind of action was taken). Long presses have the same gentle feedback. Where the ripple belongs to
 * a part of the surface only, that part listens to [touches] and draws it ([ripple] is off then).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Modifier.tap(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    buzz: Buzz = Buzz.TAP,
    scaleTo: Float = 0.96f,
    ripple: Boolean = true,
    touches: MutableInteractionSource? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val source = touches ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val buzzer = LocalBuzzer.current
    val s by animateFloatAsState(
        if (pressed && enabled && !Cookies.reduceMotion) scaleTo else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .combinedClickable(
            interactionSource = source,
            indication = if (ripple) ripple() else null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            onLongClick = onLongClick?.let { long -> { buzzer.buzz(Buzz.LONG_PRESS); long() } },
            onClick = { buzzer.buzz(buzz); onClick() },
        )
}

/** [action], with a haptic tap first: for Material buttons and menu items that take a plain onClick. */
@Composable
fun tapped(buzz: Buzz = Buzz.TAP, action: () -> Unit): () -> Unit {
    val buzzer = LocalBuzzer.current
    return { buzzer.buzz(buzz); action() }
}

/** A switch's change, with the phone's on or off feedback. */
@Composable
fun toggled(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val buzzer = LocalBuzzer.current
    return { on -> buzzer.buzz(if (on) Buzz.TOGGLE_ON else Buzz.TOGGLE_OFF); onChange(on) }
}

/** A gentle press-down effect used on most tappable surfaces. */
@Composable
fun Modifier.pressable(onClick: () -> Unit, enabled: Boolean = true, scaleTo: Float = 0.96f): Modifier =
    tap(enabled = enabled, scaleTo = scaleTo, ripple = false, onClick = onClick)

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Cookies.colors.text,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
    buzz: Buzz = Buzz.TAP,
) {
    val tintNow by animateColorAsState(if (enabled) tint else tint.copy(alpha = 0.35f), tween(180), label = "iconTint")
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .tap(enabled = enabled, onClickLabel = contentDescription, buzz = buzz, scaleTo = 0.86f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tintNow, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun AccentPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = Cookies.colors
    val ink = if (enabled) c.onMark else c.textTertiary
    Row(
        modifier
            .filled(RoundedCornerShape(50), if (enabled) c.mark else c.fill)
            .pressable(onClick, enabled)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
fun QuietPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Cookies.colors
    Row(
        modifier
            .clip(RoundedCornerShape(50)).background(c.fill)
            .pressable(onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = c.accentStrong, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = c.accentStrong)
    }
}

/** A site's favicon, or its first letter, on a small tile. */
@Composable
fun SiteIcon(label: String, bitmap: Bitmap?, size: Dp, modifier: Modifier = Modifier, corner: Dp = size / 3) {
    val c = Cookies.colors
    Box(
        modifier.size(size).clip(RoundedCornerShape(corner)).background(c.fill),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), null, Modifier.size(size * 0.56f))
        } else {
            val letter = label.trim().removePrefix("www.").firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "•"
            Text(letter, style = MaterialTheme.typography.titleMedium, fontSize = (size.value * 0.44f).sp, color = c.textSecondary)
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    RowFrame(
        title, Modifier.appearIn().tap(enabled = enabled, buzz = if (checked) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = 1f) { onChange(!checked) },
        subtitle = subtitle, icon = icon, enabled = enabled,
    ) { GlassSwitch(checked, toggled(onChange), enabled = enabled) }
}

/** The name of what follows, where it isn't a card's own title (see [Group]). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = Cookies.colors.textSecondary,
        modifier = modifier.appearIn().padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.7.dp).background(Cookies.colors.text.copy(alpha = 0.12f)))
}

/** Short messages: a glass capsule that floats up, then goes away by itself. */
@Composable
fun MessageHost(controller: BrowserController, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    val msg = controller.message
    var last by remember { mutableStateOf<UiMessage?>(null) }
    if (msg != null) last = msg
    LaunchedEffect(msg?.id) {
        if (msg != null) {
            // Undo and the pop-up / redirect notices stay only briefly (1.2 s), as asked.
            val brief = msg.actionLabel == "Undo" || msg.text == "Pop-up blocked" || msg.text.contains("redirect", ignoreCase = true)
            delay(if (brief) 1200 else if (msg.action != null) 5000 else 2600)
            controller.dismissMessage(msg.id)
        }
    }
    AnimatedVisibility(
        visible = msg != null,
        modifier = modifier,
        enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 3 },
    ) {
        val shown = last ?: return@AnimatedVisibility
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
                .glass(RoundedCornerShape(26.dp), fallback = c.raised, tint = glassTint(0.12f), blur = 12.dp, fallbackShadow = 12.dp)
                .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shown.text, style = MaterialTheme.typography.bodyMedium, color = c.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp),
            )
            if (shown.actionLabel != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    shown.actionLabel, style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .tap { controller.dismissMessage(shown.id); shown.action?.invoke() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            } else Spacer(Modifier.width(10.dp))
        }
    }
}

/**
 * While YouTube's video is alone on the screen the phone's bars are hidden, but the page under it keeps its place and size as if
 * they were there: laid out again, it would jump, and the video with it (see VideoSlide).
 */
val LocalSteadyBars = androidx.compose.runtime.compositionLocalOf { false }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun steadyStatusBars(): androidx.compose.foundation.layout.WindowInsets =
    if (LocalSteadyBars.current) androidx.compose.foundation.layout.WindowInsets.statusBarsIgnoringVisibility else androidx.compose.foundation.layout.WindowInsets.statusBars

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun steadyNavigationBars(): androidx.compose.foundation.layout.WindowInsets =
    if (LocalSteadyBars.current) androidx.compose.foundation.layout.WindowInsets.navigationBarsIgnoringVisibility else androidx.compose.foundation.layout.WindowInsets.navigationBars

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun steadyTappableElement(): androidx.compose.foundation.layout.WindowInsets =
    if (LocalSteadyBars.current) androidx.compose.foundation.layout.WindowInsets.tappableElementIgnoringVisibility else androidx.compose.foundation.layout.WindowInsets.tappableElement

/**
 * Padding for the status bar, navigation bar and keyboard as one modifier that always stays in the
 * same place in the chain; only which bars it covers changes.
 *
 * Adding or removing statusBarsPadding()/navigationBarsPadding() conditionally in front of another
 * insets modifier sends this Compose version into an endless loop when it works out which space the
 * bars already took (a StackOverflowError in UnionInsets). That was the crash after reopening the
 * app on a website, closing that tab and opening a new one.
 */
@Composable
fun Modifier.barsPadding(
    status: Boolean = false, navigation: Boolean = false, ime: Boolean = false,
    /**
     * Make room for the keyboard in one step as it starts to move, instead of following it. For web
     * pages: following it laid the page out again twenty times in a quarter of a second, and a page
     * with its box at the bottom (every chat) trembled its way up.
     */
    imeAtOnce: Boolean = false,
): Modifier {
    val s = steadyStatusBars()
    val n = steadyNavigationBars()
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val k = if (imeAtOnce) androidx.compose.foundation.layout.WindowInsets.imeAnimationTarget else androidx.compose.foundation.layout.WindowInsets.ime
    val insets = remember(status, navigation, ime, s, n, k) {
        var acc: androidx.compose.foundation.layout.WindowInsets? = null
        fun add(w: androidx.compose.foundation.layout.WindowInsets) { acc = acc?.union(w) ?: w }
        if (status) add(s)
        if (navigation) add(n)
        if (ime) add(k)
        acc ?: androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    }
    return this.windowInsetsPadding(insets)
}
