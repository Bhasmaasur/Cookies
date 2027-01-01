package app.cookies.browser.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.BuildConfig
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.updates.UpdateState
import app.cookies.browser.updates.UpdateTiming
import kotlinx.coroutines.delay

@Composable
internal fun AppUpdateSettings(controller: BrowserController, askFirst: Boolean = BuildConfig.FDROID_BUILD) {
    if (BuildConfig.PLAY_BUILD) return
    val updater = controller.app.updater
    val settings = controller.settings
    val status = updater.state
    val value = when (status) {
        is UpdateState.Available -> status.release.version
        is UpdateState.Downloading -> "${status.percent}%"
        is UpdateState.Verified -> "Install"
        UpdateState.Checking -> "Checking…"
        else -> null
    }
    // Only in F-Droid builds: a yes turns on automatic checks, or allows the one check that was tapped.
    var consentFor by remember { mutableStateOf<(() -> Unit)?>(null) }
    val started = status is UpdateState.Downloading || status is UpdateState.Checking || status is UpdateState.Verified
    fun withConsent(action: () -> Unit) {
        if (askFirst && !settings.checkAppUpdates && !started) consentFor = action else action()
    }
    LinkRow(Icons.Rounded.SystemUpdateAlt, "Check for updates", value) {
        withConsent {
            controller.updateDialogOpen = true
            if (value == null) updater.checkForUpdate()
        }
    }
    SwitchRow(
        "Automatic update alerts",
        "Checks GitHub on open and every minute while browsing. Skips private tabs and Tor.",
        settings.checkAppUpdates,
        { on -> if (on) withConsent { settings.checkAppUpdates = true } else settings.checkAppUpdates = false },
        icon = Icons.Rounded.Refresh,
        enabled = !BuildConfig.DEBUG,
    )
    consentFor?.let { action ->
        OutsideFdroidConsent(onNo = { consentFor = null }, onYes = { consentFor = null; action() })
    }
}

/** F-Droid's rule for built-in updaters: opt-in, as easy to refuse as to accept, and clear about its checks. */
@Composable
internal fun OutsideFdroidConsent(
    onNo: () -> Unit, onYes: () -> Unit, title: String = "Check outside F-Droid?",
    text: String = "Cookies can check GitHub for the developer’s own APK. F-Droid doesn’t build or review that file, " +
        "so installing it bypasses F-Droid’s checks. If you say no, updates still come through F-Droid.",
) {
    val c = Cookies.colors
    AlertDialog(
        logo = true,
        onDismissRequest = onNo,
        title = { Text(title, color = c.text) },
        text = {
            Text(text, color = c.textSecondary)
        },
        confirmButton = { TextButton(onClick = tapped(action = onYes)) { Text("Check GitHub", color = c.accentStrong) } },
        dismissButton = { TextButton(onClick = tapped(action = onNo)) { Text("No", color = c.accentStrong) } },
    )
}

/** Updates are only looked for, and offered, while someone browses normally: not in a private tab, over Tor or behind the lock. */
internal fun updatesMayAsk(controller: BrowserController) =
    controller.resumed && !controller.settings.useTor && !controller.safety.locked && !controller.inPip && controller.front?.isPrivate == false

/** Nothing else is open, typed or playing. */
@Composable
internal fun quietForUpdates(controller: BrowserController) =
    !controller.updateDialogOpen &&
        controller.topScreen == null && controller.sheet == null && controller.window == null &&
        controller.message == null && controller.fullscreenView == null && !controller.safety.nothingOnTop &&
        !controller.editingAddress && !controller.findOpen && controller.editingBookmark == null &&
        controller.importPreview == null && controller.front?.error?.warning == null &&
        controller.front?.onScreen?.playing != true && WindowInsets.ime.getBottom(LocalDensity.current) == 0

@Composable
internal fun AppUpdateDialog(controller: BrowserController) {
    if (BuildConfig.PLAY_BUILD) { StoreUpdatePrompt(controller); return }
    val c = Cookies.colors
    val updater = controller.app.updater
    val status = updater.state
    val settings = controller.settings
    val automatic = settings.checkAppUpdates && updatesMayAsk(controller)
    val busy = status is UpdateState.Downloading || status is UpdateState.Checking
    val canCheck = automatic && !BuildConfig.DEBUG && !busy && status !is UpdateState.Verified &&
        !controller.updateDialogOpen

    val foregroundAt = remember(automatic) { System.currentTimeMillis() }

    val version = when (status) {
        is UpdateState.Available -> status.release.version
        is UpdateState.Verified -> status.release.version
        else -> null
    }
    val unobstructed = automatic && version != null && quietForUpdates(controller)
    val deferred = settings.deferredUpdateVersion
    val deferredAt = settings.deferredUpdateAt
    var showPrompt by remember(version, unobstructed, deferred, deferredAt) { mutableStateOf(false) }
    LaunchedEffect(version, unobstructed, deferred, deferredAt) {
        if (version == null || !unobstructed) return@LaunchedEffect
        delay(UpdateTiming.untilReminder(version, deferred, deferredAt, System.currentTimeMillis()))
        delay(350L) // Let the screen settle before placing a button under a finger.
        showPrompt = true
    }
    // A foreground transition starts a new check. Do not replace an offer underneath a tap.
    val poll = canCheck && !showPrompt
    LaunchedEffect(poll, foregroundAt, settings.lastAppCheck, settings.lastAppAttempt, settings.appCheckRetryAfter) {
        if (!poll) return@LaunchedEffect
        delay(UpdateTiming.untilCheck(settings.lastAppCheck, settings.lastAppAttempt, System.currentTimeMillis(),
            foregroundAt, settings.appCheckRetryAfter))
        if (controller.resumed && controller.front?.isPrivate == false && !controller.safety.locked &&
            !controller.inPip && !controller.updateDialogOpen && !showPrompt) {
            updater.checkForUpdate(automatic = true, foregroundAt = foregroundAt)
        }
    }
    if (!controller.updateDialogOpen && !showPrompt) return

    var hint by remember(status) { mutableStateOf<String?>(null) }
    fun later(releaseVersion: String) {
        settings.deferredUpdateVersion = releaseVersion
        settings.deferredUpdateAt = System.currentTimeMillis()
        showPrompt = false
        controller.updateDialogOpen = false
    }
    val close: () -> Unit = {
        if (version != null) later(version) else controller.updateDialogOpen = false
    }
    if (status is UpdateState.Available) {
        UpdateOffer(
            version = status.release.version, size = status.release.size, onLater = close,
            onUpdate = {
                controller.updateDialogOpen = true
                settings.deferredUpdateVersion = ""
                updater.download()
            },
        )
        return
    }
    val detail = when (status) {
        UpdateState.Idle -> "Check GitHub for a stable release of Cookies."
        UpdateState.Checking -> "Checking GitHub for the latest stable release…"
        UpdateState.Current -> "You’re up to date. This phone has Cookies ${BuildConfig.VERSION_NAME}."
        is UpdateState.Problem -> status.message
        is UpdateState.Available -> return
        is UpdateState.Downloading -> if (status.percent == 100) "Checking the file and its signature…" else "Downloading Cookies ${status.release.version} · ${status.percent}%"
        is UpdateState.Verified -> "Cookies ${status.release.version} matches this app’s signature. Android will ask before installing. If asked, allow Cookies to install apps, return here and tap Install again. You can turn that permission off afterwards."
    }
    AlertDialog(
        logo = true,
        onDismissRequest = close,
        title = { Text("Cookies updates") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(detail, color = c.textSecondary)
                if (status is UpdateState.Downloading)
                    LinearProgressIndicator(progress = { status.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), color = c.accentStrong)
                else if (status is UpdateState.Checking)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), color = c.accentStrong)
                hint?.let { Text(it, modifier = Modifier.padding(top = 10.dp), color = c.accentStrong) }
            }
        },
        confirmButton = {
            when (status) {
                is UpdateState.Verified -> TextButton(onClick = tapped {
                    controller.updateDialogOpen = true
                    hint = updater.install(controller.activity)
                }) { Text("Install", color = c.accentStrong) }
                is UpdateState.Problem, UpdateState.Idle -> TextButton(onClick = tapped { updater.checkForUpdate() }) { Text("Check again", color = c.accentStrong) }
                else -> TextButton(onClick = close) { Text(if (busy) "Hide" else "Done", color = c.accentStrong) }
            }
        },
        dismissButton = {
            when {
                busy -> TextButton(onClick = tapped {
                    updater.cancel()
                    if (status is UpdateState.Downloading) later(status.release.version) else close()
                }) { Text("Cancel", color = c.accentStrong) }
                status is UpdateState.Verified -> TextButton(onClick = tapped { updater.discard(); close() }) { Text("Discard", color = c.accentStrong) }
                status !is UpdateState.Current -> TextButton(onClick = close) { Text("Later", color = c.textSecondary) }
                else -> Unit
            }
        },
    )
}

/** A compact offer for automatic checks and the manual entry in About Cookies. */
@Composable
internal fun UpdateOffer(version: String, size: Long, onLater: () -> Unit, onUpdate: () -> Unit) {
    val c = Cookies.colors
    AlertDialog(
        logo = true,
        onDismissRequest = onLater,
        title = { Text("Update available", color = c.text) },
        text = {
            Text(
                "Download Cookies $version (" + formatBytes(size) + ") from GitHub?",
                color = c.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = tapped(action = onUpdate)) { Text("Update", color = c.accentStrong) }
        },
        dismissButton = {
            TextButton(onClick = tapped(action = onLater)) { Text("Later", color = c.textSecondary) }
        },
    )
}
