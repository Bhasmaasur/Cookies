package app.cookies.browser.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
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

@Composable
internal fun IconPicker(controller: BrowserController) {
    val current = LocalCookieIcon.current
    val c = Cookies.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 278.dp) 4 else 5
            Column {
                CookieIcon.entries.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { style ->
                            val chosen = current == style
                            Box(
                                Modifier.weight(1f).height(60.dp)
                                    .semantics { contentDescription = style.label; selected = chosen; role = Role.RadioButton }
                                    .tap(onClickLabel = "Use " + style.label) { (controller.activity as? MainActivity)?.chooseIcon(style) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(53.dp).then(if (chosen) Modifier.border(2.dp, c.accentStrong, RoundedCornerShape(32)) else Modifier),
                                    contentAlignment = Alignment.Center) { CookieTile(style, 43.dp) }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Text(current.label + " · Launcher and browser", color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
    }
}
