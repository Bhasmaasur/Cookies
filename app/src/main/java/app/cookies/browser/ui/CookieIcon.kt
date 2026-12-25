package app.cookies.browser.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
internal enum class CookieIcon(val label: String, val art: Int) {
    Classic("Classic", R.drawable.cookies_icon_fg),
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
    if (style == CookieIcon.Classic) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCookieIcon provides CookieIcon.Classic) {
            CookieMark(size, modifier)
        }
    } else {
        val shape = RoundedCornerShape(28)
        Image(painterResource(style.art), null, modifier.size(size).clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape))
    }
}

/** Icons that belong together, as they lie in the folder. */
internal val iconShelves: List<Pair<String, List<CookieIcon>>> = listOf(
    "Cookies" to listOf(CookieIcon.Classic, CookieIcon.Orbit, CookieIcon.Matcha, CookieIcon.Honey, CookieIcon.Neon),
    "Festivals" to listOf(CookieIcon.Holi, CookieIcon.Diwali, CookieIcon.Christmas, CookieIcon.NewYear),
    "Nature" to listOf(CookieIcon.Sakura, CookieIcon.Glacier, CookieIcon.Lava),
    "Characters" to listOf(CookieIcon.Pirate, CookieIcon.Ghost),
    "Bhasmaasur" to listOf(CookieIcon.Bhasmaasur, CookieIcon.Crescent, CookieIcon.Inferno, CookieIcon.Grove),
)

/** All the icons in one line of Customize: a folder, like on the phone's own home screen, with the one in use in front. */
@Composable
internal fun IconFolder(controller: BrowserController) {
    val c = Cookies.colors
    val current = LocalCookieIcon.current
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)
            .tap(onClickLabel = "Choose an app icon") { controller.open(app.cookies.browser.Screen.APP_ICONS) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val inside = remember(current) { listOf(current) + listOf(CookieIcon.Holi, CookieIcon.Orbit, CookieIcon.Bhasmaasur, CookieIcon.Sakura).filter { it != current }.take(3) }
        Column(
            Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(c.text.copy(alpha = 0.08f)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            inside.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { two.forEach { CookieTile(it, 19.dp) } } }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("App icon", color = c.text, style = MaterialTheme.typography.bodyLarge)
            Text(current.label + " · ${CookieIcon.entries.size} to choose from", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textSecondary)
    }
}

/** The folder, opened. */
@Composable
internal fun AppIconsScreen(controller: BrowserController) {
    val c = Cookies.colors
    val current = LocalCookieIcon.current
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("App icon", onBack = { controller.closeScreen() })
        Column(Modifier.weight(1f).elastic().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CookieTile(current, 84.dp)
                Spacer(Modifier.height(10.dp))
                Text(current.label, style = MaterialTheme.typography.titleLarge, color = c.text)
                Text("On your home screen and in the browser", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            for ((shelf, icons) in iconShelves) {
                SectionLabel(shelf)
                Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).padding(horizontal = 4.dp, vertical = 10.dp)) {
                    icons.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { style -> IconChoice(controller, style, style == current, Modifier.weight(1f)) }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Text(
                "Some home screens take a moment to show the new icon.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun IconChoice(controller: BrowserController, style: CookieIcon, chosen: Boolean, modifier: Modifier) {
    val c = Cookies.colors
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) { contentDescription = style.label; selected = chosen; role = Role.RadioButton }
            .tap(onClickLabel = "Use " + style.label) { (controller.activity as? MainActivity)?.chooseIcon(style) }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(62.dp).then(if (chosen) Modifier.border(2.dp, c.accentStrong, RoundedCornerShape(32)) else Modifier),
            contentAlignment = Alignment.Center,
        ) { CookieTile(style, 50.dp) }
        Spacer(Modifier.height(4.dp))
        Text(style.label, style = MaterialTheme.typography.bodySmall, color = if (chosen) c.text else c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
