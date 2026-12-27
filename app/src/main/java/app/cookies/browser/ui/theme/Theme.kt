package app.cookies.browser.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.R
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.data.ColourCode

val SerifFamily = FontFamily(
    Font(R.font.cookies_serif_regular, FontWeight.Normal),
    Font(R.font.cookies_serif_medium, FontWeight.Medium),
)

/** Inter: made for screens, with the open shapes and even weight of a system typeface. */
val SansFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Choose the higher-contrast foreground for each swatch, button and icon. */
fun onAccentFor(accent: Color): Color {
    val luminance = accent.luminance()
    val whiteContrast = 1.05f / (luminance + 0.05f)
    val blackContrast = (luminance + 0.05f) / 0.05f
    return if (blackContrast > whiteContrast) Color.Black else Color.White
}

@Immutable
data class CookiesColors(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val danger: Color,
    val sheet: Color,
    val isDark: Boolean,
    /** What the quiet washes are mixed from. */
    val wash: Color = Color(0xFF787880),
    /** The look of the app icon in use; none for the app's own colours. */
    val look: Look? = null,
    /** The look's second colour, for as long as the first is the look's own too. */
    val second: Color? = null,
) {
    /** The accent where it has to stand out, such as a tick: a white accent on a white page gives way to one that shows. */
    val mark: Color get() = if (contrast(accent, background) >= 1.6f && contrast(accent, raised) >= 1.6f) accent else accentStrong
    val onMark: Color get() = if (second != null) lookInk(mark) else onAccentFor(mark)

    /** A quiet wash for a field, a chip or a control: see-through, so it sits right on any card, sheet or glass. */
    val fill: Color get() = wash.copy(alpha = if (isDark) 0.24f else 0.12f)
    val fillStrong: Color get() = wash.copy(alpha = if (isDark) 0.36f else 0.20f)
}

/** These colours on their way to [other]. */
internal fun CookiesColors.towards(other: CookiesColors, t: Float): CookiesColors {
    fun mix(of: (CookiesColors) -> Color) = lerp(of(this), of(other), t)
    return CookiesColors(
        background = mix { it.background }, surface = mix { it.surface }, raised = mix { it.raised }, border = mix { it.border },
        text = mix { it.text }, textSecondary = mix { it.textSecondary }, textTertiary = mix { it.textTertiary },
        accent = mix { it.accent }, accentStrong = mix { it.accentStrong }, accentSoft = mix { it.accentSoft }, onAccent = mix { it.onAccent },
        danger = mix { it.danger }, sheet = mix { it.sheet }, isDark = if (t < 0.5f) isDark else other.isDark,
        wash = mix { it.wash }, look = other.look, second = other.second,
    )
}

private fun lightColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.light),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFFFFFFF),
    border = Color(0xFFDCDCE1),
    text = Color(0xFF0B0B0D),
    textSecondary = Color(0xFF636368),
    textTertiary = Color(0xFF8A8A8F),
    accent = accent,
    accentStrong = lerp(accent, Color.Black, 0.12f),
    accentSoft = accent.copy(alpha = 0.12f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFD70015),
    sheet = Color(0xFFF2F2F7),
    isDark = false,
)

private fun darkColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.dark),
    surface = Color(0xFF2C2C2E),
    raised = Color(0xFF38383A),
    border = Color(0xFF444447),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFAEAEB2),
    textTertiary = Color(0xFF8E8E93),
    accent = accent,
    accentStrong = lerp(accent, Color.White, 0.18f),
    accentSoft = accent.copy(alpha = 0.22f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFFF6961),
    sheet = Color(0xFF242426),
    isDark = true,
)

/** Night: pure black, for OLED screens and dark rooms. Cards are lifted off the black. */
private fun nightColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.night),
    surface = Color(0xFF1C1C1E),
    raised = Color(0xFF2C2C2E),
    border = Color(0xFF363638),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA1A1A6),
    textTertiary = Color(0xFF8E8E93),
    accent = accent,
    accentStrong = lerp(accent, Color.White, 0.18f),
    accentSoft = accent.copy(alpha = 0.24f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFFF6961),
    sheet = Color(0xFF161618),
    isDark = true,
)

val LightCookies = lightColors(Color(0xFFC05308))
val DarkCookies = darkColors(Color(0xFFC05308))

val LocalCookies = staticCompositionLocalOf { LightCookies }

/** True when the person asked for less animation. */
val LocalReduceMotion = staticCompositionLocalOf { false }

object Cookies {
    val colors: CookiesColors
        @Composable get() = LocalCookies.current
    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current
}

/**
 * One scale for the whole app, from the large title of a screen down to a caption. Big type is bold and
 * set tight, small type is regular and set a little looser, so a page reads at a glance: where am I,
 * what's here, what's it about.
 */
private fun typography(serifHeadings: Boolean): Typography {
    val heading = if (serifHeadings) SerifFamily else SansFamily
    val bold = if (serifHeadings) FontWeight.Medium else FontWeight.Bold
    val semi = if (serifHeadings) FontWeight.Medium else FontWeight.SemiBold
    fun head(w: FontWeight, size: Double, line: Double, track: Double) =
        TextStyle(fontFamily = heading, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (if (serifHeadings) track / 2 else track).sp)
    fun text(w: FontWeight, size: Double, line: Double, track: Double) =
        TextStyle(fontFamily = SansFamily, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp)
    return Typography(
        displaySmall = head(bold, 33.0, 40.0, -1.05),
        headlineMedium = head(bold, 27.0, 33.0, -0.8),
        headlineSmall = head(bold, 21.5, 27.0, -0.5),
        titleLarge = head(semi, 19.5, 25.0, -0.42),
        titleMedium = text(FontWeight.SemiBold, 16.5, 22.0, -0.3),
        titleSmall = text(FontWeight.SemiBold, 14.5, 20.0, -0.2),
        bodyLarge = text(FontWeight.Normal, 16.5, 22.0, -0.3),
        bodyMedium = text(FontWeight.Normal, 14.5, 20.0, -0.18),
        bodySmall = text(FontWeight.Normal, 12.5, 17.0, -0.06),
        labelLarge = text(FontWeight.SemiBold, 15.0, 20.0, -0.22),
        labelMedium = text(FontWeight.Medium, 12.5, 16.0, -0.06),
        labelSmall = text(FontWeight.Medium, 11.0, 14.0, 0.0),
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

/**
 * Colours that follow a home photo: its lively colour becomes the accent, and the backgrounds,
 * surfaces and borders take on a gentle wash of its main colour.
 */
private fun photoColors(dark: Boolean, accent: Color, tint: Color): CookiesColors {
    val base = if (dark) darkColors(accent) else lightColors(accent)
    val wash = if (dark) 0.14f else 0.10f
    fun tinted(c: Color, k: Float = wash) = lerp(c, tint, k).copy(alpha = c.alpha)
    return base.copy(
        background = tinted(base.background),
        surface = tinted(base.surface, wash * 1.3f),
        raised = tinted(base.raised, wash * 0.6f),
        border = tinted(base.border, wash * 1.5f),
        sheet = tinted(base.sheet),
    )
}

internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return maxOf(x, y) / minOf(x, y)
}

/** Keep chosen fills exact. Choose legible text and foreground icons separately. */
private fun CookiesColors.withContrast(): CookiesColors {
    val ink = onAccentFor(background)
    val surfaces = listOf(background, surface, raised, sheet)
    fun readable(color: Color): Color {
        if (surfaces.all { contrast(color, it) >= 4.5f }) return color
        var low = 0f
        var high = 1f
        repeat(9) {
            val mid = (low + high) / 2f
            if (surfaces.all { contrast(lerp(color, ink, mid), it) >= 4.5f }) high = mid else low = mid
        }
        return lerp(color, ink, high)
    }
    return copy(
        text = readable(text), textSecondary = readable(textSecondary), textTertiary = readable(textTertiary),
        accentStrong = readable(accent), danger = readable(danger),
    )
}

private fun mixedBackground(bg: Color, accent: Color): CookiesColors {
    val dark = onAccentFor(bg) == Color.White
    val base = if (dark) darkColors(accent) else lightColors(accent)
    val ink = if (dark) Color.White else Color.Black
    // Near middle grey, move surfaces away from the foreground to preserve contrast.
    fun shade(amount: Float): Color {
        val candidate = lerp(bg, ink, amount)
        return if (contrast(candidate, ink) >= 4.5f) candidate
        else lerp(bg, if (dark) Color.Black else Color.White, amount)
    }
    // On a light colour, cards are lighter still, like paper on a table. On white there's nothing lighter: a touch of grey.
    val paper = lerp(bg, Color.White, 0.72f)
    val lift = !dark && contrast(paper, bg) >= 1.05f
    return base.copy(
        background = bg,
        surface = if (lift) paper else shade(if (dark) 0.065f else 0.045f),
        raised = if (lift) lerp(bg, Color.White, 0.86f) else shade(if (dark) 0.105f else 0.03f),
        sheet = if (lift) lerp(bg, Color.White, 0.12f) else shade(0.035f), border = shade(0.19f),
        isDark = dark,
    )
}

/**
 * The colour someone [chose] for the page, as a theme wears it. Dark stays dark: a bright colour becomes a deep shade of
 * itself. And a deep one that was [chosenInDark] becomes a pale one in Light. What you pick for the theme you're in is what you get.
 */
internal fun worn(chose: Color, dark: Boolean, chosenInDark: Boolean): Color {
    val deep = chose.luminance() <= 0.05f
    val (hue, saturation) = hsvOf(chose)
    return when {
        dark && !deep -> Color.hsv(hue, (saturation * 1.6f).coerceAtMost(0.62f), 0.16f)
        !dark && deep && chosenInDark -> Color.hsv(hue, (saturation * 0.2f).coerceAtMost(0.13f), 0.975f)
        else -> chose
    }
}

/** The main colour: one the person mixed, or else the app icon's, or the app's own caramel. */
internal fun accentOf(setting: String, look: Look?, dark: Boolean): Color =
    if (setting == ColourCode.DEFAULT_ACCENT && look != null) look.accent(dark) else Color(ColourCode.accent(setting))

internal fun browserColors(
    dark: Boolean, night: Boolean, accent: Color, backgroundTone: BackgroundTone,
    photoAccent: Color? = null, photoTint: Color? = null, customBackground: Color? = null,
    /** From the app icon. Colours the person mixed, or took from a photo, go before it. */
    look: Look? = null,
): CookiesColors {
    val picked = photoAccent ?: accent
    val second = look?.second?.takeIf { picked == look.accent || picked == look.accentDark }
    fun CookiesColors.dressed() = withContrast().copy(look = look, second = second, onAccent = if (second != null) lookInk(picked) else onAccentFor(picked))
    if (customBackground != null && !night) return mixedBackground(customBackground, picked).dressed()
    val base = when {
        look != null && backgroundTone == BackgroundTone.DEFAULT && photoTint == null -> lookColors(look, dark, night, picked)
        night -> nightColors(picked)
        backgroundTone == BackgroundTone.DEFAULT && photoAccent != null && photoTint != null ->
            photoColors(dark, photoAccent, photoTint)
        dark -> darkColors(picked)
        else -> lightColors(picked)
    }
    if (backgroundTone == BackgroundTone.DEFAULT) return base.dressed()
    val bg = Color(backgroundTone.argb(dark, night))
    fun shade(amount: Float) = lerp(bg, if (base.isDark) Color.White else Color.Black, amount)
    return base.copy(
        background = bg,
        surface = shade(if (base.isDark) 0.065f else 0.045f),
        raised = lerp(bg, Color.White, if (base.isDark) 0.09f else 0.65f),
        border = shade(0.16f),
        sheet = if (base.isDark) shade(0.035f) else bg,
        textSecondary = if (base.isDark) Color(0xFFCED0D7) else Color(0xFF47454D),
        textTertiary = if (base.isDark) Color(0xFFB6BAC5) else Color(0xFF58565F),
    ).dressed()
}

@Composable
fun CookiesTheme(
    dark: Boolean,
    /** All-black Night theme (implies [dark]). */
    night: Boolean = false,
    accent: Color = Color(0xFFC05308),
    customBackground: Color? = null,
    backgroundTone: BackgroundTone = BackgroundTone.DEFAULT,
    serifHeadings: Boolean = true,
    reduceMotion: Boolean = false,
    /** From the home photo, when the person wants the app to match it. */
    photoAccent: Color? = null,
    photoTint: Color? = null,
    /** What the app icon in use does to the whole app. */
    look: Look? = null,
    content: @Composable () -> Unit,
) {
    val c = remember(dark, night, accent, backgroundTone, photoAccent, photoTint, customBackground, look) {
        browserColors(dark, night, accent, backgroundTone, photoAccent, photoTint, customBackground, look)
    }
    CookiesTheme(c, serifHeadings, reduceMotion, content)
}

/** The app in the colours [c]. */
@Composable
fun CookiesTheme(c: CookiesColors, serifHeadings: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val type = remember(serifHeadings) { typography(serifHeadings) }
    val scheme = if (c.isDark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.text,
        secondary = c.accent, onSecondary = c.onAccent, secondaryContainer = c.accentSoft, onSecondaryContainer = c.text,
        background = c.background, onBackground = c.text, surface = c.background, onSurface = c.text,
        surfaceVariant = c.surface, onSurfaceVariant = c.textSecondary, outline = c.border, outlineVariant = c.border,
        surfaceContainerLowest = c.background, surfaceContainerLow = c.sheet, surfaceContainer = c.sheet,
        surfaceContainerHigh = c.raised, surfaceContainerHighest = c.surface, error = c.danger,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.text,
        secondary = c.accent, onSecondary = c.onAccent, secondaryContainer = c.accentSoft, onSecondaryContainer = c.text,
        background = c.background, onBackground = c.text, surface = c.background, onSurface = c.text,
        surfaceVariant = c.surface, onSurfaceVariant = c.textSecondary, outline = c.border, outlineVariant = c.border,
        surfaceContainerLowest = c.raised, surfaceContainerLow = c.sheet, surfaceContainer = c.sheet,
        surfaceContainerHigh = c.background, surfaceContainerHighest = c.surface, error = c.danger,
    )
    CompositionLocalProvider(LocalCookies provides c, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
    }
}
