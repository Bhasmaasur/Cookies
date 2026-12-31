package app.cookies.browser.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** What lies, faintly, behind the home page. Each is drawn in ui/Scenes.kt. */
enum class Scene {
    NONE, STARS, BUBBLES, DRIPS, SEEDS, LEAVES, CHIPS, DOTS, PETALS, CONFETTI, SLICES, CHERRIES, STEAM, HORIZON, WAVES, PINES, RIBBONS, SPARKS,
    RAYS, SPIRAL, FEATHERS, RAIN, DUNES, SPRINKLES, RINGS, HEARTS, SWIRLS, WAFFLE, ARCS, SHINE, LINES, STARLETS, DAISIES, MOON, CLOUDS, CLOVERS,
    PAWS, ICING, FACETS, POWDER, LAMPS, SNOW, FIREWORKS, BATS, LANTERNS, EGGS, COMBS, PEAKS, ORBITS, GRID, GHOSTS, FLAMES,
    /** The only one that is another picture by day than at night. */
    SKY,
}

/**
 * What an app icon does to the whole app. Choosing one gives every screen its colours: the buttons and
 * switches, the pages and cards, the glass, the tiles in the settings, and a scene of its own at home.
 */
@Immutable
class Look(accent: Long, second: Long, val scene: Scene, ground: Long = accent, accentDark: Long = accent) {
    /** The main colour: buttons, switches, links and ticks. */
    val accent = Color(accent)
    /** Its partner: in the light and the scene at home, and in the settings' tiles. */
    val second = Color(second)
    /** What pages and cards take their tint from. A grey one leaves them grey. */
    val ground = Color(ground)
    /** For the dark themes, where [accent] would sink into the page. */
    val accentDark = Color(accentDark)

    fun accent(dark: Boolean) = if (dark) accentDark else accent
}

/** Hue (0..360), saturation and brightness (0..1). */
internal fun hsvOf(c: Color): FloatArray {
    val max = maxOf(c.red, c.green, c.blue)
    val d = max - minOf(c.red, c.green, c.blue)
    val hue = when {
        d < 0.002f -> 0f
        max == c.red -> 60f * (((c.green - c.blue) / d + 6f) % 6f)
        max == c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }
    return floatArrayOf(hue % 360f, if (max <= 0f) 0f else d / max, max)
}

/** [c] moved round the colour circle. */
internal fun turned(c: Color, by: Float, brightness: Float = 0f): Color {
    val (h, s, v) = hsvOf(c)
    return Color.hsv((h + by + 360f) % 360f, s, v.coerceAtLeast(brightness))
}

/** What's written on a button in a look's own colour: white, as soon as it's easy to read in the size buttons use. */
internal fun lookInk(fill: Color): Color = if (contrast(fill, Color.White) >= 3f) Color.White else onAccentFor(fill)

/** The pages, cards and words of a look, before their contrast is seen to. */
internal fun lookColors(look: Look, dark: Boolean, night: Boolean, accent: Color): CookiesColors {
    val (hue, depth) = hsvOf(look.ground)
    // Yellow is the brightest of colours: the same dose of it hardly shows.
    val dose = depth * if (hue in 38f..75f) 1.35f else 1f
    fun tone(saturation: Float, brightness: Float) = Color.hsv(hue, (saturation * dose).coerceIn(0f, 1f), brightness)
    return if (dark) CookiesColors(
        background = if (night) Color.Black else tone(0.62f, 0.135f),
        surface = if (night) tone(0.62f, 0.150f) else tone(0.60f, 0.235f),
        raised = if (night) tone(0.56f, 0.210f) else tone(0.54f, 0.300f),
        border = if (night) tone(0.40f, 0.260f) else tone(0.36f, 0.360f),
        text = Color.White,
        textSecondary = tone(0.12f, if (night) 0.67f else 0.73f),
        textTertiary = tone(0.14f, 0.60f),
        accent = accent, accentStrong = lerp(accent, Color.White, 0.18f), accentSoft = accent.copy(alpha = 0.24f), onAccent = lookInk(accent),
        danger = Color(0xFFFF6961),
        sheet = if (night) tone(0.62f, 0.105f) else tone(0.60f, 0.180f),
        isDark = true,
        wash = tone(0.40f, 0.62f),
    ) else CookiesColors(
        background = tone(0.115f, 0.975f),
        surface = tone(0.022f, 1f),
        raised = tone(0.012f, 1f),
        border = tone(0.17f, 0.87f),
        text = tone(0.55f, 0.095f),
        textSecondary = tone(0.24f, 0.41f),
        textTertiary = tone(0.18f, 0.54f),
        accent = accent, accentStrong = lerp(accent, Color.Black, 0.12f), accentSoft = accent.copy(alpha = 0.13f), onAccent = lookInk(accent),
        danger = Color(0xFFD70015),
        sheet = tone(0.085f, 0.985f),
        isDark = false,
        wash = tone(0.62f, 0.52f),
    )
}

/**
 * The colour of a settings tile in a look: six near relatives of its two colours, so a page of tiles
 * belongs together and still tells its rows apart. Always deep enough for the white drawing on it.
 */
internal fun lookTile(accent: Color, second: Color, kind: Int): Color {
    // A step from orange towards yellow ends in olive. Those colours step the other way.
    fun near(c: Color, by: Float): Color {
        val hue = hsvOf(c)[0]
        val there = (hue + by + 360f) % 360f
        return turned(c, if (there in 48f..100f && hue !in 62f..130f) -by * 0.8f else by)
    }
    var tile = when (kind % 6) {
        0 -> accent
        1 -> second
        2 -> near(accent, 20f)
        3 -> near(second, -20f)
        4 -> near(accent, -20f)
        else -> near(second, 20f)
    }
    repeat(40) {
        if (contrast(tile, Color.White) >= 2.7f) return tile
        val (h, s, v) = hsvOf(tile)
        tile = Color.hsv(h, if (s < 0.06f) s else (s * 1.05f).coerceAtMost(1f), v * 0.95f)
    }
    return tile
}
