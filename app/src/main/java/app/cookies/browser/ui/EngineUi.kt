package app.cookies.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.BuildConfig
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.updates.EngineState
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

/** Settings → Downloads → Video engine: its version, a newer one, and the way back. */
@Composable
internal fun EngineSettings(controller: BrowserController, askFirst: Boolean = BuildConfig.FDROID_BUILD) {
    if (BuildConfig.PLAY_BUILD) return
    val c = Cookies.colors
    val s = controller.settings
    val updater = controller.app.engineUpdater
    val engine = controller.app.site.current
    val state = updater.state
    val scope = rememberCoroutineScope()
    val consent = rememberEngineConsent(askFirst && !s.checkEngine)
    Group("Video engine", note = "yt-dlp reads YouTube and other video pages. When a site changes, a newer version often makes downloads work again. Cookies checks its makers’ signature before using it.") {
        RowFrame(
            "Engine ${engine.label}", icon = Icons.Rounded.Movie,
            subtitle = engineLine(state) ?: if (engine.downloaded) "Downloaded" else "Came with Cookies",
        ) {
            when {
                state.busy -> CircularProgressIndicator(color = c.accentStrong, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                state is EngineState.Available -> QuietPill("Update", { updater.update() })
                else -> QuietPill("Check", { consent { updater.look() } })
            }
        }
        SwitchRow(
            "Tell me about new versions", "Looks at GitHub once a day at most, when you open Download from a link. Not in private tabs or with Tor.",
            s.checkEngine, { on -> if (on) consent { s.checkEngine = true } else s.checkEngine = false }, Icons.Rounded.Refresh,
        )
        if (engine.downloaded) LinkRow(Icons.Rounded.SettingsBackupRestore, "Go back to the built-in engine", null) {
            if (!state.busy) scope.launch {
                val done = runCatching { controller.app.site.useBuiltIn() }.getOrDefault(false)
                if (done) updater.reset()
                controller.showMessage(if (done) "Using the engine that came with Cookies" else "A download is using the engine. Try again when it’s done.")
            }
        }
    }
}

/** What the updater is doing or found, in a line; null when there's nothing to say. */
internal fun engineLine(state: EngineState): String? = when (state) {
    EngineState.Idle -> null
    EngineState.Looking -> "Looking for a newer version…"
    is EngineState.Newest -> "Up to date"
    is EngineState.Available -> "Version ${state.release.label} is out · about 3 MB"
    is EngineState.Downloading -> "Downloading… ${state.percent}%"
    EngineState.Testing -> "Trying it out. Running downloads finish first…"
    is EngineState.Updated -> "Updated"
    is EngineState.Problem -> state.message
}

/**
 * Under a link or a download that the engine couldn't read: one button that gets a newer engine, if there is one,
 * and tries again.
 */
@Composable
internal fun EngineHelp(controller: BrowserController, modifier: Modifier = Modifier, retry: () -> Unit) {
    if (BuildConfig.PLAY_BUILD) return
    val c = Cookies.colors
    val updater = controller.app.engineUpdater
    val state = updater.state
    val consent = rememberEngineConsent(BuildConfig.FDROID_BUILD && !controller.settings.checkEngine)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        when {
            state is EngineState.Available -> AccentPill("Update engine and try again", { updater.update(retry) }, icon = Icons.Rounded.SystemUpdateAlt)
            state.busy -> {
                CircularProgressIndicator(color = c.accentStrong, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(engineLine(state).orEmpty(), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            }
            state is EngineState.Newest && state.early -> Text(
                "You have the newest engine. The site may have changed only just now, so try again tomorrow.",
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 6.dp),
            )
            else -> QuietPill(if (state is EngineState.Problem) "Look again" else "Look for a newer engine", { consent { updater.look(early = true) } }, icon = Icons.Rounded.Refresh)
        }
    }
    if (state is EngineState.Problem) Text(
        state.message, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
    )
}

/** Once a day at most, as "Download from a link" opens. Nobody asked, so nothing is said when it fails. */
@Composable
internal fun LookForEngineQuietly(controller: BrowserController) = LaunchedEffect(Unit) {
    val s = controller.settings
    val now = System.currentTimeMillis()
    val lately = s.lastEngineCheck in (now - TimeUnit.DAYS.toMillis(1))..now
    if (BuildConfig.PLAY_BUILD || !s.checkEngine || s.useTor || lately || BuildConfig.DEBUG || controller.front?.isPrivate != false) return@LaunchedEffect
    s.lastEngineCheck = now
    controller.app.engineUpdater.look(quietly = true)
}

/** In F-Droid builds, asks before anything comes from outside F-Droid (as AppUpdateSettings does); otherwise just goes on. */
@Composable
private fun rememberEngineConsent(ask: Boolean): (() -> Unit) -> Unit {
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    waiting?.let { action ->
        OutsideFdroidConsent(
            onNo = { waiting = null }, onYes = { waiting = null; action() }, title = "Look outside F-Droid?",
            text = "Cookies can get newer versions of its video engine from GitHub, where its makers publish and sign them. F-Droid doesn’t " +
                "build or review them, so using one bypasses F-Droid’s checks. If you say no, a newer engine still comes with updates through F-Droid.",
        )
    }
    return { action -> if (ask) waiting = action else action() }
}
