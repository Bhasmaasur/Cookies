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

val SerifFamily = FontFamily(
    Font(R.font.cookies_serif_regular, FontWeight.Normal),
    Font(R.font.cookies_serif_medium, FontWeight.Medium),
)

val SansFamily = FontFamily(
    Font(R.font.cookies_sans_regular, FontWeight.Normal),
    Font(R.font.cookies_sans_medium, FontWeight.Medium),
    Font(R.font.cookies_sans_semibold, FontWeight.SemiBold),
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
) {
    /** The accent where it has to stand out, such as a tick: a white accent on a white page gives way to one that shows. */
    val mark: Color get() = if (contrast(accent, background) >= 1.6f && contrast(accent, raised) >= 1.6f) accent else accentStrong
    val onMark: Color get() = onAccentFor(mark)
}

private fun lightColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.light),
    surface = Color(0xFFF0EEE6),
    raised = Color(0xFFFFFFFF),
    border = Color(0xFFE5E2D8),
    text = Color(0xFF1F1E1D),
    textSecondary = Color(0xFF6B6A63),
    textTertiary = Color(0xFF9C9A92),
    accent = accent,
    accentStrong = lerp(accent, Color.Black, 0.12f),
    accentSoft = accent.copy(alpha = 0.12f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFB4442E),
    sheet = Color(0xFFFAF9F5),
    isDark = false,
)

private fun darkColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.dark),
    surface = Color(0xFF30302E),
    raised = Color(0xFF34332F),
    border = Color(0xFF3F3E3A),
    text = Color(0xFFF5F4EF),
    textSecondary = Color(0xFFADABA2),
    textTertiary = Color(0xFF7F7D76),
    accent = accent,
    accentStrong = lerp(accent, Color.White, 0.18f),
    accentSoft = accent.copy(alpha = 0.17f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFE5826B),
    sheet = Color(0xFF2B2A28),
    isDark = true,
)

/** Night: pure black, for OLED screens and dark rooms. Surfaces are only just lifted off the black. */
private fun nightColors(accent: Color) = CookiesColors(
    background = Color(BackgroundTone.DEFAULT.night),
    surface = Color(0xFF111111),
    raised = Color(0xFF161616),
    border = Color(0xFF242424),
    text = Color(0xFFF2F2F2),
    textSecondary = Color(0xFFA3A3A3),
    textTertiary = Color(0xFF6E6E6E),
    accent = accent,
    accentStrong = lerp(accent, Color.White, 0.18f),
    accentSoft = accent.copy(alpha = 0.18f),
    onAccent = onAccentFor(accent),
    danger = Color(0xFFE5826B),
    sheet = Color(0xFF0A0A0A),
    isDark = true,
)

val LightCookies = lightColors(Color(0xFFD97757))
val DarkCookies = darkColors(Color(0xFFD97757))

val LocalCookies = staticCompositionLocalOf { LightCookies }

/** True when the person asked for less animation. */
val LocalReduceMotion = staticCompositionLocalOf { false }

object Cookies {
    val colors: CookiesColors
        @Composable get() = LocalCookies.current
    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current
}

private fun typography(serifHeadings: Boolean): Typography {
    val heading = if (serifHeadings) SerifFamily else SansFamily
    val headWeight = if (serifHeadings) FontWeight.Normal else FontWeight.Medium
    return Typography(
        displaySmall = TextStyle(fontFamily = heading, fontWeight = headWeight, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp),
        headlineMedium = TextStyle(fontFamily = heading, fontWeight = headWeight, fontSize = 29.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
        headlineSmall = TextStyle(fontFamily = heading, fontWeight = headWeight, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
        titleLarge = TextStyle(fontFamily = heading, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp),
        titleMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 14.5.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Normal, fontSize = 14.5.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 14.5.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp),
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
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

private fun contrast(a: Color, b: Color): Float {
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
    return base.copy(
        background = bg, surface = shade(0.065f), raised = shade(0.105f),
        sheet = shade(0.035f), border = shade(0.19f),
        isDark = dark,
    )
}

internal fun browserColors(
    dark: Boolean, night: Boolean, accent: Color, backgroundTone: BackgroundTone,
    photoAccent: Color? = null, photoTint: Color? = null, customBackground: Color? = null,
): CookiesColors {
    val picked = photoAccent ?: accent
    if (customBackground != null) return mixedBackground(customBackground, picked).withContrast()
    val base = when {
        night -> nightColors(picked)
        backgroundTone == BackgroundTone.DEFAULT && photoAccent != null && photoTint != null ->
            photoColors(dark, photoAccent, photoTint)
        dark -> darkColors(picked)
        else -> lightColors(picked)
    }
    if (backgroundTone == BackgroundTone.DEFAULT) return base.withContrast()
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
    ).withContrast()
}

@Composable
fun CookiesTheme(
    dark: Boolean,
    /** All-black Night theme (implies [dark]). */
    night: Boolean = false,
    accent: Color = Color(0xFFD97757),
    customBackground: Color? = null,
    backgroundTone: BackgroundTone = BackgroundTone.DEFAULT,
    serifHeadings: Boolean = true,
    reduceMotion: Boolean = false,
    /** From the home photo, when the person wants the app to match it. */
    photoAccent: Color? = null,
    photoTint: Color? = null,
    content: @Composable () -> Unit,
) {
    val c = remember(dark, night, accent, backgroundTone, photoAccent, photoTint, customBackground) {
        browserColors(dark, night, accent, backgroundTone, photoAccent, photoTint, customBackground)
    }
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
