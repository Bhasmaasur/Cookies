package app.cookies.browser.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.R
import app.cookies.browser.data.Settings
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.Look
import app.cookies.browser.ui.theme.Scene

// PackageManager keeps this choice across upgrades. No separate preference can get out of sync.
internal enum class CookieIcon(
    val label: String,
    /** The whole icon, for showing it as a tile. */
    val art: Int,
    /** Just the cookie, see-through around it; none for the drawn scenes. */
    val cookie: Int?,
    /** What it does to the whole app. */
    val look: Look? = null,
) {
    /** The logo: a white cookie on Sunflower's sky. By day the whole app has that sky, and at night its stars. Where the cookie stands large, it's their moon. */
    Sky("Sky", R.drawable.glaze_sky, R.drawable.glaze_sky_fg, Look(0xFF2A82D8, 0xFF4FA6F2, Scene.SKY, 0xFF2C80EA, 0xFF7CC4F8)),
    /** The golden cookie, in the app's own colours: the logo of 2.0 and 2.1. */
    Classic("Golden", R.drawable.glaze_golden, R.drawable.glaze_golden_fg),
    Midnight("Midnight", R.drawable.glaze_midnight, R.drawable.glaze_midnight_fg, Look(0xFFE08A24, 0xFFFFD27A, Scene.STARS, 0xFF8A8AA6)),
    Clear("Clear", R.drawable.glaze_clear, R.drawable.glaze_clear_fg, Look(0xFF4A7BD0, 0xFF9CC4F0, Scene.BUBBLES, 0xFF7FA6DC, 0xFF7FB0F0)),
    DoubleChoc("Double Choc", R.drawable.glaze_doublechoc, R.drawable.glaze_doublechoc_fg, Look(0xFF7A4526, 0xFFC99872, Scene.DRIPS, 0xFFA8683C, 0xFFC98A5E)),
    Strawberry("Strawberry", R.drawable.glaze_strawberry, R.drawable.glaze_strawberry_fg, Look(0xFFE23D68, 0xFFFF9DB4, Scene.SEEDS, 0xFFFF6F91, 0xFFFF6F91)),
    Pistachio("Pistachio", R.drawable.glaze_pistachio, R.drawable.glaze_pistachio_fg, Look(0xFF6A9428, 0xFFB5D36A, Scene.LEAVES, 0xFF9CC048, 0xFF9CC650)),
    MintChip("Mint Chip", R.drawable.glaze_mintchip, R.drawable.glaze_mintchip_fg, Look(0xFF14967C, 0xFF7FE3CB, Scene.CHIPS, 0xFF3CC4A6, 0xFF4CD4B6)),
    Blueberry("Blueberry", R.drawable.glaze_blueberry, R.drawable.glaze_blueberry_fg, Look(0xFF4757CC, 0xFF9FAEFF, Scene.DOTS, 0xFF6C7CF0, 0xFF8794FF)),
    RedVelvet("Red Velvet", R.drawable.glaze_redvelvet, R.drawable.glaze_redvelvet_fg, Look(0xFFB9271F, 0xFFF0A294, Scene.CHIPS, 0xFFD8483C, 0xFFEE5F52)),
    Lemon("Lemon", R.drawable.glaze_lemon, R.drawable.glaze_lemon_fg, Look(0xFFC99700, 0xFFFFDB3D, Scene.SLICES, 0xFFF5CC20, 0xFFF7CE2E)),
    Lavender("Lavender", R.drawable.glaze_lavender, R.drawable.glaze_lavender_fg, Look(0xFF8450DA, 0xFFC9A8FF, Scene.PETALS, 0xFFA778F2, 0xFFB48CFF)),
    Confetti("Confetti", R.drawable.glaze_confetti, R.drawable.glaze_confetti_fg, Look(0xFF2A8FE0, 0xFFFF7AB0, Scene.CONFETTI, 0xFF6CBCF5, 0xFF58B4FF)),
    Mango("Mango", R.drawable.glaze_mango, R.drawable.glaze_mango_fg, Look(0xFFEE7410, 0xFFFFC83D, Scene.SLICES, 0xFFFFA928, 0xFFFF9A34)),
    Peach("Peach", R.drawable.glaze_peach, R.drawable.glaze_peach_fg, Look(0xFFEA6644, 0xFFFFB99C, Scene.PETALS, 0xFFFF9A72, 0xFFFF8E6A)),
    Cherry("Cherry", R.drawable.glaze_cherry, R.drawable.glaze_cherry_fg, Look(0xFFC01C40, 0xFF5FAE52, Scene.CHERRIES, 0xFFE23C5E, 0xFFF2506E)),
    Chai("Chai", R.drawable.glaze_chai, R.drawable.glaze_chai_fg, Look(0xFF94602F, 0xFFD9AE78, Scene.STEAM, 0xFFC08A50, 0xFFD8A062)),
    Sunset("Sunset", R.drawable.glaze_sunset, R.drawable.glaze_sunset_fg, Look(0xFFF0506A, 0xFF9A3CE0, Scene.HORIZON, 0xFFFF6C6C, 0xFFFF7084)),
    Ocean("Ocean", R.drawable.glaze_ocean, R.drawable.glaze_ocean_fg, Look(0xFF1080C6, 0xFF28C4D8, Scene.WAVES, 0xFF2BA6DC, 0xFF36B4EE)),
    Forest("Forest", R.drawable.glaze_forest, R.drawable.glaze_forest_fg, Look(0xFF17805A, 0xFF8CCB5A, Scene.PINES, 0xFF36A878, 0xFF40BE88)),
    Berry("Berry", R.drawable.glaze_berry, R.drawable.glaze_berry_fg, Look(0xFFC2337A, 0xFF8A3AA8, Scene.DOTS, 0xFFDC4C98, 0xFFF0609E)),
    Aurora("Aurora", R.drawable.glaze_aurora, R.drawable.glaze_aurora_fg, Look(0xFF3D7BE8, 0xFFA35BFF, Scene.RIBBONS, 0xFF5A78F0, 0xFF5CC8FF)),
    Flame("Flame", R.drawable.glaze_flame, R.drawable.glaze_flame_fg, Look(0xFFEE5426, 0xFFFFB62E, Scene.SPARKS, 0xFFF06A3C, 0xFFFF7A44)),
    Sunrise("Sunrise", R.drawable.glaze_sunrise, R.drawable.glaze_sunrise_fg, Look(0xFFEE6A44, 0xFFF2598A, Scene.RAYS, 0xFFFF9A5C, 0xFFFF8A5C)),
    Twilight("Twilight", R.drawable.glaze_twilight, R.drawable.glaze_twilight_fg, Look(0xFF7150DC, 0xFFF58AB8, Scene.STARS, 0xFF8468E8, 0xFFA08CFF)),
    Galaxy("Galaxy", R.drawable.glaze_galaxy, R.drawable.glaze_galaxy_fg, Look(0xFF8450F2, 0xFF4FC0FF, Scene.SPIRAL, 0xFF7A48E0, 0xFFA680FF)),
    Peacock("Peacock", R.drawable.glaze_peacock, R.drawable.glaze_peacock_fg, Look(0xFF0C8C94, 0xFFEDB83A, Scene.FEATHERS, 0xFF1FB0AC, 0xFF2CC8C0)),
    Storm("Storm", R.drawable.glaze_storm, R.drawable.glaze_storm_fg, Look(0xFF4E6888, 0xFF9FB8D4, Scene.RAIN, 0xFF6C88A8, 0xFF8FB0D4)),
    Desert("Desert", R.drawable.glaze_desert, R.drawable.glaze_desert_fg, Look(0xFFC2602E, 0xFFF2B26A, Scene.DUNES, 0xFFE89A5C, 0xFFF0904E)),
    Donut("Donut", R.drawable.glaze_donut, R.drawable.glaze_donut_fg, Look(0xFFEA4A94, 0xFFEFB262, Scene.SPRINKLES, 0xFFFF8CC0, 0xFFFF7AB6)),
    Cream("Cream", R.drawable.glaze_cream, R.drawable.glaze_cream_fg, Look(0xFF56688A, 0xFFF096B4, Scene.RINGS, 0xFF8CA2C4, 0xFFF29ABA)),
    Macaron("Macaron", R.drawable.glaze_macaron, R.drawable.glaze_macaron_fg, Look(0xFFE8608F, 0xFF48C49C, Scene.DOTS, 0xFF6CD4AE, 0xFFFF8CB4)),
    Dipped("Dipped", R.drawable.glaze_dipped, R.drawable.glaze_dipped_fg, Look(0xFFB4662A, 0xFF6A3A1E, Scene.DRIPS, 0xFFE0A058, 0xFFF0A858)),
    JamHeart("Jam Heart", R.drawable.glaze_jamheart, R.drawable.glaze_jamheart_fg, Look(0xFFD81638, 0xFFF6B860, Scene.HEARTS, 0xFFF2907C, 0xFFFF5A70)),
    Cinnamon("Cinnamon", R.drawable.glaze_cinnamon, R.drawable.glaze_cinnamon_fg, Look(0xFFA65E26, 0xFFE2A866, Scene.SWIRLS, 0xFFD09050, 0xFFE29A58)),
    Waffle("Waffle", R.drawable.glaze_waffle, R.drawable.glaze_waffle_fg, Look(0xFFC97C0C, 0xFFFFD055, Scene.WAFFLE, 0xFFF0B83C, 0xFFF5B03C)),
    Rainbow("Rainbow", R.drawable.glaze_rainbow, R.drawable.glaze_rainbow_fg, Look(0xFF5A6AEE, 0xFFFF7A9A, Scene.ARCS, 0xFF98A8F5, 0xFF8C9CFF)),
    Gold("Gold", R.drawable.glaze_gold, R.drawable.glaze_gold_fg, Look(0xFFB07C14, 0xFFF2CE6A, Scene.SHINE, 0xFFD8B054, 0xFFE8BE58)),
    RoseGold("Rose Gold", R.drawable.glaze_rosegold, R.drawable.glaze_rosegold_fg, Look(0xFFBA6450, 0xFFEDB09E, Scene.SHINE, 0xFFDC9484, 0xFFEDA592)),
    Silver("Silver", R.drawable.glaze_silver, R.drawable.glaze_silver_fg, Look(0xFF64708A, 0xFFB4C0D4, Scene.SHINE, 0xFFA0ACC4, 0xFFB8C4D8)),
    Copper("Copper", R.drawable.glaze_copper, R.drawable.glaze_copper_fg, Look(0xFFB45C2A, 0xFFFFB888, Scene.SHINE, 0xFFD08858, 0xFFEE9660)),
    Titanium("Titanium", R.drawable.glaze_titanium, R.drawable.glaze_titanium_fg, Look(0xFF76706A, 0xFFBDB6AC, Scene.SHINE, 0xFFACA69C, 0xFFCFC8BE)),
    Paper("Paper", R.drawable.glaze_paper, R.drawable.glaze_paper_fg, Look(0xFF2F2F34, 0xFFA8A8B2, Scene.LINES, 0xFFA0A0A0, 0xFFF2F2F5)),
    Ink("Ink", R.drawable.glaze_ink, R.drawable.glaze_ink_fg, Look(0xFF1C1C1F, 0xFF7C7C86, Scene.SWIRLS, 0xFF909090, 0xFFF4F4F6)),
    Emerald("Emerald", R.drawable.glaze_emerald, R.drawable.glaze_emerald_fg, Look(0xFF0C8E58, 0xFF5CE0A4, Scene.FACETS, 0xFF2CB47C, 0xFF34CC8A)),
    Ruby("Ruby", R.drawable.glaze_ruby, R.drawable.glaze_ruby_fg, Look(0xFFCC1438, 0xFFFF8CA0, Scene.FACETS, 0xFFEA4462, 0xFFFF5876)),
    Sapphire("Sapphire", R.drawable.glaze_sapphire, R.drawable.glaze_sapphire_fg, Look(0xFF1C50DC, 0xFF7CA8FF, Scene.FACETS, 0xFF3C74F0, 0xFF6C9CFF)),
    Amethyst("Amethyst", R.drawable.glaze_amethyst, R.drawable.glaze_amethyst_fg, Look(0xFF8434D4, 0xFFCE9AFF, Scene.FACETS, 0xFFA05CE4, 0xFFBC84FF)),
    Opal("Opal", R.drawable.glaze_opal, R.drawable.glaze_opal_fg, Look(0xFF7A74D8, 0xFF6CD4C8, Scene.FACETS, 0xFFB8A8EC, 0xFFB8B0FF)),
    Heart("Heart", R.drawable.glaze_heart, R.drawable.glaze_heart_fg, Look(0xFFEC3E70, 0xFFF5A85A, Scene.HEARTS, 0xFFFF7C9C, 0xFFFF6E94)),
    Star("Star", R.drawable.glaze_star, R.drawable.glaze_star_fg, Look(0xFFDE8E08, 0xFF7F92F0, Scene.STARLETS, 0xFF7C8CEE, 0xFFFFC040)),
    Flower("Flower", R.drawable.glaze_flower, R.drawable.glaze_flower_fg, Look(0xFFDC7A20, 0xFFF08CA8, Scene.DAISIES, 0xFFFFB260, 0xFFFFA04C)),
    Moon("Moon", R.drawable.glaze_moon, R.drawable.glaze_moon_fg, Look(0xFF4A5CB4, 0xFFE8B84A, Scene.MOON, 0xFF5C70C8, 0xFF98A6F8)),
    Cloud("Cloud", R.drawable.glaze_cloud, R.drawable.glaze_cloud_fg, Look(0xFF2478DC, 0xFF9CCEFF, Scene.CLOUDS, 0xFF5CA8F2, 0xFF64ACFF)),
    Clover("Clover", R.drawable.glaze_clover, R.drawable.glaze_clover_fg, Look(0xFF2A8C3C, 0xFF9ADB62, Scene.CLOVERS, 0xFF6CC455, 0xFF62CC6C)),
    Kitty("Kitty", R.drawable.glaze_kitty, R.drawable.glaze_kitty_fg, Look(0xFFDE7822, 0xFFFF94AA, Scene.PAWS, 0xFFFFB064, 0xFFFFA04E)),
    Paw("Paw", R.drawable.glaze_paw, R.drawable.glaze_paw_fg, Look(0xFF3C72CC, 0xFFD89A54, Scene.PAWS, 0xFF7CA4E8, 0xFF78A8FA)),
    Gingerbread("Gingerbread", R.drawable.glaze_gingerbread, R.drawable.glaze_gingerbread_fg, Look(0xFFA85A24, 0xFF3CB87C, Scene.ICING, 0xFF5CC090, 0xFFE2955A)),
    Holi("Holi", R.drawable.biscuit_holi, null, Look(0xFFDC1A78, 0xFF14B4CC, Scene.POWDER, 0xFFF04C98, 0xFFFF5AA4)),
    Diwali("Diwali", R.drawable.biscuit_diwali, null, Look(0xFFC24A12, 0xFFFFB62E, Scene.LAMPS, 0xFFD8503C, 0xFFFF9838)),
    Christmas("Christmas", R.drawable.biscuit_christmas, null, Look(0xFFC4222C, 0xFF2E9A54, Scene.SNOW, 0xFF48AC68, 0xFFF25A5E)),
    NewYear("New Year", R.drawable.biscuit_newyear, null, Look(0xFF3A48C8, 0xFFF0B830, Scene.FIREWORKS, 0xFF4C5CDC, 0xFF8C98FF)),
    Halloween("Halloween", R.drawable.glaze_halloween, R.drawable.glaze_halloween_fg, Look(0xFFE46C0A, 0xFF7E4CC8, Scene.BATS, 0xFF8450C4, 0xFFFF9030)),
    Eid("Eid", R.drawable.glaze_eid, R.drawable.glaze_eid_fg, Look(0xFF0B7C5E, 0xFFE2AE3C, Scene.LANTERNS, 0xFF1E9E7C, 0xFF3CCB9E)),
    Easter("Easter", R.drawable.glaze_easter, R.drawable.glaze_easter_fg, Look(0xFFDC5C98, 0xFFA48CFF, Scene.EGGS, 0xFFF29CC4, 0xFFFF90BE)),
    Sakura("Sakura", R.drawable.biscuit_sakura, null, Look(0xFFD84A84, 0xFFFFA8C8, Scene.PETALS, 0xFFF284AC, 0xFFFF86B2)),
    Honey("Honey", R.drawable.biscuit_honey, null, Look(0xFFBE7A04, 0xFFFFC93C, Scene.COMBS, 0xFFF0AC24, 0xFFF5B02C)),
    Glacier("Glacier", R.drawable.biscuit_glacier, null, Look(0xFF1F78C8, 0xFF8CD4FF, Scene.PEAKS, 0xFF58B4F0, 0xFF6CC4FF)),
    Lava("Lava", R.drawable.biscuit_lava, null, Look(0xFFDC3E10, 0xFFFF9A1E, Scene.SPARKS, 0xFFD84A30, 0xFFFF6A34)),
    Matcha("Matcha", R.drawable.biscuit_matcha, null, Look(0xFF4A8A34, 0xFFA6E27C, Scene.STEAM, 0xFF60B070, 0xFF90D868)),
    Lotus("Lotus", R.drawable.glaze_lotus, R.drawable.glaze_lotus_fg, Look(0xFFD4428A, 0xFF3CB4A8, Scene.RINGS, 0xFF5CC8BC, 0xFFFF7CB4)),
    Sunflower("Sunflower", R.drawable.glaze_sunflower, R.drawable.glaze_sunflower_fg, Look(0xFFD08A00, 0xFF4CA0E8, Scene.DAISIES, 0xFF7CC0F2, 0xFFFFC42C)),
    Pirate("Pirate", R.drawable.biscuit_pirate, null, Look(0xFF1C5CB0, 0xFFE2483E, Scene.WAVES, 0xFF2C70C0, 0xFF5CA2F4)),
    Ghost("Ghost", R.drawable.biscuit_ghost, null, Look(0xFF7C52D2, 0xFFC6AEFF, Scene.GHOSTS, 0xFF9870E6, 0xFFB898FF)),
    Orbit("Orbit", R.drawable.biscuit_orbit, null, Look(0xFF8A3CD8, 0xFF2CC8C8, Scene.ORBITS, 0xFF7C44D0, 0xFFC084FF)),
    Neon("Neon", R.drawable.biscuit_neon, null, Look(0xFFD61CB0, 0xFF14B8F0, Scene.GRID, 0xFF6C48EC, 0xFFFF4CD0)),
    Bhasmaasur("Bhasmaasur", R.drawable.biscuit_bhasmaasur, null, Look(0xFFA81CC4, 0xFFE86CFF, Scene.FLAMES, 0xFFA830C8, 0xFFDC5CF5)),
    Crescent("Crescent", R.drawable.biscuit_crescent, null, Look(0xFF0C76C8, 0xFF58D0FF, Scene.MOON, 0xFF1C80D0, 0xFF48BCFF)),
    Inferno("Inferno", R.drawable.biscuit_inferno, null, Look(0xFFD83C08, 0xFFFFAE20, Scene.FLAMES, 0xFFE05A20, 0xFFFF7A28)),
    Grove("Grove", R.drawable.biscuit_grove, null, Look(0xFF1E8A3C, 0xFF90E060, Scene.LEAVES, 0xFF38A858, 0xFF58D070)),
    Original("Original", R.drawable.cookies_icon_fg, null, Look(0xFF1C1C1E, 0xFF8E8E96, Scene.CHIPS, 0xFF909090, 0xFFF4F4F6));

    /** A small white cookie can hardly be seen on a light page. There it stays on its tile. */
    val needsTile get() = this == Sky

    /**
     * The icon's entry on the home screen. The first one, "Classic", always wears the app's logo, whichever that is: whoever
     * has the logo keeps the entry on their home screen when the logo changes, and gets the new one. So Golden has one of its own.
     */
    fun component(context: Context) = entry(context, when (this) { STANDARD -> "Classic"; Classic -> "Golden"; else -> name })

    fun activate(context: Context) {
        val pm = context.packageManager
        val enable = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val disable = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val flags = PackageManager.DONT_KILL_APP
        val mine = component(context)
        val first = STANDARD.component(context)
        // Only the entries that change: with this many, asking the phone about each one again would take a moment.
        val others = CookieIcon.entries.map { it.component(context) }
            .filter { it != mine && pm.getComponentEnabledSetting(it).let { now -> now == enable || (it == first && now != disable) } }
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(
                listOf(PackageManager.ComponentEnabledSetting(mine, enable, flags)) + others.map { PackageManager.ComponentEnabledSetting(it, disable, flags) },
            )
        } else {
            // Enable first. Even an interrupted switch leaves a working launcher entry.
            pm.setComponentEnabledSetting(mine, enable, flags)
            for (other in others) pm.setComponentEnabledSetting(other, disable, flags)
        }
        note(context, this)
    }

    companion object {
        private const val KEY = "app_icon"
        /** Set once the entries mean what they do since 2.1.2, when the logo changed for the first time. */
        private const val MOVED = "app_icon_sunflower"

        /** The app's logo: what you have until you choose another icon. */
        val STANDARD get() = Sky

        private fun entry(context: Context, name: String) = ComponentName(context, "app.cookies.browser.launcher.$name")

        /** The icon as Cookies last saw it. */
        fun last(context: Context): CookieIcon? = Settings.open(context).getString(KEY, null)?.let { name -> entries.firstOrNull { it.name == name } }

        /** The one found last time is asked about first, so a start doesn't ask the phone about all of them. */
        fun active(context: Context): CookieIcon {
            fun state(entry: ComponentName) = context.packageManager.getComponentEnabledSetting(entry)
            fun on(icon: CookieIcon) = state(icon.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            keepGolden(context)
            val seen = last(context)
            // The logo is on until another icon is chosen, without ever having been switched on.
            if (seen != null && (on(seen) || seen == STANDARD && state(seen.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)) return seen
            return (CookieIcon.entries.firstOrNull { on(it) } ?: STANDARD).also { note(context, it) }
        }

        /**
         * Up to 2.1 the first entry was Golden's. Whoever went back to Golden after another icon chose it, and keeps it.
         * Whoever never chose any has the logo, and gets the new one.
         */
        private fun keepGolden(context: Context) {
            val prefs = Settings.open(context)
            if (prefs.getBoolean(MOVED, false)) return
            prefs.edit().putBoolean(MOVED, true).apply()
            val chosen = context.packageManager.getComponentEnabledSetting(STANDARD.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            if (chosen && last(context) == Classic) runCatching { Classic.activate(context) }
        }

        private fun note(context: Context, icon: CookieIcon) { Settings.open(context).edit().putString(KEY, icon.name).apply() }
    }
}

internal val LocalCookieIcon = compositionLocalOf { CookieIcon.STANDARD }

@Composable
internal fun CookieTile(style: CookieIcon, size: Dp, modifier: Modifier = Modifier) {
    if (style == CookieIcon.Original) { OriginalTile(size, modifier); return }
    val shape = RoundedCornerShape(27)
    // The rim of a glass tile: bright where the light comes from, and again where it leaves.
    val rim = androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.32f)))
    Image(painterResource(style.art), null, modifier.size(size).clip(shape).border(0.8.dp, rim, shape))
}

/** Icons that belong together, as they lie in the folder. */
internal val iconShelves: List<Pair<String, List<CookieIcon>>> = listOf(
    "Cookies" to listOf(CookieIcon.Sky, CookieIcon.Sunflower, CookieIcon.Classic, CookieIcon.Midnight, CookieIcon.Clear, CookieIcon.DoubleChoc),
    "Treats" to listOf(CookieIcon.Donut, CookieIcon.Cream, CookieIcon.Macaron, CookieIcon.Dipped, CookieIcon.JamHeart, CookieIcon.Cinnamon, CookieIcon.Waffle, CookieIcon.Rainbow),
    "Flavours" to listOf(CookieIcon.Strawberry, CookieIcon.Pistachio, CookieIcon.MintChip, CookieIcon.Blueberry, CookieIcon.RedVelvet, CookieIcon.Lemon, CookieIcon.Lavender, CookieIcon.Confetti, CookieIcon.Mango, CookieIcon.Peach, CookieIcon.Cherry, CookieIcon.Chai),
    "Moods" to listOf(CookieIcon.Sunset, CookieIcon.Ocean, CookieIcon.Forest, CookieIcon.Berry, CookieIcon.Aurora, CookieIcon.Flame, CookieIcon.Sunrise, CookieIcon.Twilight, CookieIcon.Galaxy, CookieIcon.Peacock, CookieIcon.Storm, CookieIcon.Desert),
    "Gems" to listOf(CookieIcon.Emerald, CookieIcon.Ruby, CookieIcon.Sapphire, CookieIcon.Amethyst, CookieIcon.Opal),
    "Metals" to listOf(CookieIcon.Gold, CookieIcon.RoseGold, CookieIcon.Silver, CookieIcon.Copper, CookieIcon.Titanium, CookieIcon.Paper, CookieIcon.Ink),
    "Shapes" to listOf(CookieIcon.Heart, CookieIcon.Star, CookieIcon.Flower, CookieIcon.Moon, CookieIcon.Cloud, CookieIcon.Clover, CookieIcon.Kitty, CookieIcon.Paw, CookieIcon.Gingerbread),
    "Festivals" to listOf(CookieIcon.Holi, CookieIcon.Diwali, CookieIcon.Christmas, CookieIcon.NewYear, CookieIcon.Halloween, CookieIcon.Eid, CookieIcon.Easter),
    "Nature" to listOf(CookieIcon.Sakura, CookieIcon.Honey, CookieIcon.Glacier, CookieIcon.Lava, CookieIcon.Matcha, CookieIcon.Lotus),
    "Characters" to listOf(CookieIcon.Pirate, CookieIcon.Ghost, CookieIcon.Orbit, CookieIcon.Neon),
    "Bhasmaasur" to listOf(CookieIcon.Bhasmaasur, CookieIcon.Crescent, CookieIcon.Inferno, CookieIcon.Grove),
    "Where it began" to listOf(CookieIcon.Original),
)

/** All the icons in one line of Customize: a folder, like on the phone's own home screen, with the one in use in front. */
@Composable
internal fun IconFolder(controller: BrowserController) {
    val c = Cookies.colors
    val current = LocalCookieIcon.current
    Row(
        Modifier.fillMaxWidth().tap(onClickLabel = "Choose an app icon", scaleTo = 1f) { controller.open(app.cookies.browser.Screen.APP_ICONS) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val inside = remember(current) { listOf(current) + listOf(CookieIcon.Sunset, CookieIcon.Aurora, CookieIcon.Strawberry, CookieIcon.Heart).filter { it != current }.take(3) }
        Column(
            Modifier.size(64.dp).clip(RoundedCornerShape(19.dp)).background(c.fillStrong).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            inside.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { two.forEach { CookieTile(it, 22.dp) } } }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("App icon", color = c.text, style = MaterialTheme.typography.bodyLarge)
            Text(current.label + " \u00b7 ${CookieIcon.entries.size} looks for the whole app", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** The folder, opened. Only the shelves on the screen are there: this many pictures at once would hold the page up. */
@Composable
internal fun AppIconsScreen(controller: BrowserController) {
    val c = Cookies.colors
    val current = LocalCookieIcon.current
    val state = rememberLazyListState()
    val px = with(LocalDensity.current) { 46.dp.toPx() }
    PageFrame("App icon", onBack = { controller.closeScreen() }, gone = { state.titleGone(px) }) { room ->
        LazyColumn(Modifier.fillMaxSize().elastic(), state, contentPadding = room) {
            item { LargeTitle("App icon") }
            item {
                Column(
                    Modifier.padding(start = PageMargin, end = PageMargin, bottom = 24.dp).fillMaxWidth().clip(CardShape).background(c.background).homeLight(true).glassEdge(CardShape).padding(vertical = 26.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CookieTile(current, 112.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(current.label, style = MaterialTheme.typography.headlineSmall, color = c.text)
                    Text("The icon you choose gives the whole app its look", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center)
                }
            }
            items(iconShelves, key = { it.first }) { (shelf, icons) ->
                Column(Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = 20.dp)) {
                    GroupTitle(shelf)
                    Column(Modifier.clip(CardShape).background(c.surface).padding(horizontal = 6.dp, vertical = 12.dp)) {
                        icons.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { style -> IconChoice(controller, style, style == current, Modifier.weight(1f)) }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Want other colours with this icon? Mix your own in Customize, under Colours. Some home screens take a moment to show the new icon.",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}

@Composable
private fun IconChoice(controller: BrowserController, style: CookieIcon, chosen: Boolean, modifier: Modifier) {
    val c = Cookies.colors
    Column(
        modifier.clip(RoundedCornerShape(18.dp))
            .semantics(mergeDescendants = true) { contentDescription = style.label; selected = chosen; role = Role.RadioButton }
            .tap(onClickLabel = "Use " + style.label) { (controller.activity as? MainActivity)?.chooseIcon(style) }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(70.dp).then(if (chosen) Modifier.border(2.5.dp, c.mark, RoundedCornerShape(31)) else Modifier),
            contentAlignment = Alignment.Center,
        ) { CookieTile(style, 60.dp) }
        Spacer(Modifier.height(5.dp))
        Text(style.label, style = if (chosen) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall, color = if (chosen) c.text else c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The style of the launch screen in [mode] with [icon] (see values-v31/splash_looks.xml). */
internal fun launchTheme(context: Context, mode: ThemeMode, icon: CookieIcon): Int {
    fun of(theme: String, plain: Int): Int {
        if (icon.look == null) return plain
        val own = context.resources.getIdentifier("Cookies.Splash.$theme.${icon.name}", "style", context.packageName)
        return if (own != 0) own else plain
    }
    return when (mode) {
        ThemeMode.NIGHT -> R.style.Cookies_Splash_Black
        ThemeMode.DARK -> of("Dark", R.style.Cookies_Splash_Dark)
        ThemeMode.LIGHT -> of("Light", R.style.Cookies_Splash_Light)
        ThemeMode.SYSTEM -> of("System", R.style.Cookies_Splash_System)
    }
}
