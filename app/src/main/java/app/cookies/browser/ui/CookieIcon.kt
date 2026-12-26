package app.cookies.browser.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.R
import app.cookies.browser.ui.theme.Cookies

// PackageManager keeps this choice across upgrades. No separate preference can get out of sync.
internal enum class CookieIcon(
    val label: String,
    /** The whole icon, for showing it as a tile. */
    val art: Int,
    /** Just the cookie, see-through around it; none for the drawn scenes. */
    val cookie: Int? = null,
) {
    /** The app's own mark. (Its launcher entry keeps the name it had, so nobody's home screen loses it.) */
    Classic("Golden", R.drawable.glaze_golden, R.drawable.glaze_golden_fg),
    Midnight("Midnight", R.drawable.glaze_midnight, R.drawable.glaze_midnight_fg),
    Clear("Clear", R.drawable.glaze_clear, R.drawable.glaze_clear_fg),
    DoubleChoc("Double Choc", R.drawable.glaze_doublechoc, R.drawable.glaze_doublechoc_fg),
    Strawberry("Strawberry", R.drawable.glaze_strawberry, R.drawable.glaze_strawberry_fg),
    Pistachio("Pistachio", R.drawable.glaze_pistachio, R.drawable.glaze_pistachio_fg),
    MintChip("Mint Chip", R.drawable.glaze_mintchip, R.drawable.glaze_mintchip_fg),
    Blueberry("Blueberry", R.drawable.glaze_blueberry, R.drawable.glaze_blueberry_fg),
    RedVelvet("Red Velvet", R.drawable.glaze_redvelvet, R.drawable.glaze_redvelvet_fg),
    Lemon("Lemon", R.drawable.glaze_lemon, R.drawable.glaze_lemon_fg),
    Lavender("Lavender", R.drawable.glaze_lavender, R.drawable.glaze_lavender_fg),
    Confetti("Confetti", R.drawable.glaze_confetti, R.drawable.glaze_confetti_fg),
    Sunset("Sunset", R.drawable.glaze_sunset, R.drawable.glaze_sunset_fg),
    Ocean("Ocean", R.drawable.glaze_ocean, R.drawable.glaze_ocean_fg),
    Forest("Forest", R.drawable.glaze_forest, R.drawable.glaze_forest_fg),
    Berry("Berry", R.drawable.glaze_berry, R.drawable.glaze_berry_fg),
    Aurora("Aurora", R.drawable.glaze_aurora, R.drawable.glaze_aurora_fg),
    Flame("Flame", R.drawable.glaze_flame, R.drawable.glaze_flame_fg),
    Gold("Gold", R.drawable.glaze_gold, R.drawable.glaze_gold_fg),
    RoseGold("Rose Gold", R.drawable.glaze_rosegold, R.drawable.glaze_rosegold_fg),
    Silver("Silver", R.drawable.glaze_silver, R.drawable.glaze_silver_fg),
    Paper("Paper", R.drawable.glaze_paper, R.drawable.glaze_paper_fg),
    Ink("Ink", R.drawable.glaze_ink, R.drawable.glaze_ink_fg),
    Heart("Heart", R.drawable.glaze_heart, R.drawable.glaze_heart_fg),
    Star("Star", R.drawable.glaze_star, R.drawable.glaze_star_fg),
    Flower("Flower", R.drawable.glaze_flower, R.drawable.glaze_flower_fg),
    Original("Original", R.drawable.cookies_icon_fg),
    Christmas("Christmas", R.drawable.biscuit_christmas),
    NewYear("New Year", R.drawable.biscuit_newyear),
    Orbit("Orbit", R.drawable.biscuit_orbit),
    Matcha("Matcha", R.drawable.biscuit_matcha),
    Holi("Holi", R.drawable.biscuit_holi),
    Diwali("Diwali", R.drawable.biscuit_diwali),
    Glacier("Glacier", R.drawable.biscuit_glacier),
    Lava("Lava", R.drawable.biscuit_lava),
    Sakura("Sakura", R.drawable.biscuit_sakura),
    Pirate("Pirate", R.drawable.biscuit_pirate),
    Ghost("Ghost", R.drawable.biscuit_ghost),
    Honey("Honey", R.drawable.biscuit_honey),
    Neon("Neon", R.drawable.biscuit_neon),
    Bhasmaasur("Bhasmaasur", R.drawable.biscuit_bhasmaasur),
    Crescent("Crescent", R.drawable.biscuit_crescent),
    Inferno("Inferno", R.drawable.biscuit_inferno),
    Grove("Grove", R.drawable.biscuit_grove);

    fun component(context: Context) = ComponentName(context, "app.cookies.browser.launcher." + name)
    fun activate(context: Context) {
        val pm = context.packageManager
        val enable = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val disable = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val flags = PackageManager.DONT_KILL_APP
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(entries.map {
                PackageManager.ComponentEnabledSetting(it.component(context), if (it == this) enable else disable, flags)
            })
        } else {
            // Enable first. Even an interrupted switch leaves a working launcher entry.
            pm.setComponentEnabledSetting(component(context), enable, flags)
            for (other in entries) if (other != this) pm.setComponentEnabledSetting(other.component(context), disable, flags)
        }
    }

    companion object {
        fun active(context: Context) = entries.firstOrNull {
            context.packageManager.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: Classic
    }
}

internal val LocalCookieIcon = compositionLocalOf { CookieIcon.Classic }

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
    "Cookies" to listOf(CookieIcon.Classic, CookieIcon.Midnight, CookieIcon.Clear, CookieIcon.DoubleChoc),
    "Flavours" to listOf(CookieIcon.Strawberry, CookieIcon.Pistachio, CookieIcon.MintChip, CookieIcon.Blueberry, CookieIcon.RedVelvet, CookieIcon.Lemon, CookieIcon.Lavender, CookieIcon.Confetti),
    "Moods" to listOf(CookieIcon.Sunset, CookieIcon.Ocean, CookieIcon.Forest, CookieIcon.Berry, CookieIcon.Aurora, CookieIcon.Flame),
    "Metals" to listOf(CookieIcon.Gold, CookieIcon.RoseGold, CookieIcon.Silver, CookieIcon.Paper, CookieIcon.Ink),
    "Shapes" to listOf(CookieIcon.Heart, CookieIcon.Star, CookieIcon.Flower),
    "Festivals" to listOf(CookieIcon.Holi, CookieIcon.Diwali, CookieIcon.Christmas, CookieIcon.NewYear),
    "Nature" to listOf(CookieIcon.Sakura, CookieIcon.Honey, CookieIcon.Glacier, CookieIcon.Lava, CookieIcon.Matcha),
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
            Text(current.label + " \u00b7 ${CookieIcon.entries.size} to choose from", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** The folder, opened. */
@Composable
internal fun AppIconsScreen(controller: BrowserController) {
    val c = Cookies.colors
    val current = LocalCookieIcon.current
    Page("App icon", onBack = { controller.closeScreen() }) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CookieTile(current, 112.dp)
            Spacer(Modifier.height(14.dp))
            Text(current.label, style = MaterialTheme.typography.headlineSmall, color = c.text)
            Text("On your home screen and in the browser", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        for ((shelf, icons) in iconShelves) {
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
        Text(
            "Some home screens take a moment to show the new icon.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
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
