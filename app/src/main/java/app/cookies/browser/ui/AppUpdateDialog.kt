package app.cookies.browser.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.BuildConfig
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.updates.UpdateState

@Composable
internal fun AppUpdateSettings(controller: BrowserController) {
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
    LinkRow(Icons.Rounded.SystemUpdateAlt, "Check for updates", value) {
        controller.updateDialogOpen = true
        if (value == null) updater.checkForUpdate()
    }
    SwitchRow(
        "Check daily for app updates",
        "Contact GitHub when you open Cookies, at most once a day. Skips private tabs and Tor. Downloads always need your tap.",
        settings.checkAppUpdates,
        { settings.checkAppUpdates = it },
        enabled = !BuildConfig.DEBUG,
    )
}

@Composable
internal fun AppUpdateDialog(controller: BrowserController) {
    val c = Cookies.colors
    val updater = controller.app.updater
    val status = updater.state
    val offer = status as? UpdateState.Available
    val home = controller.front?.let { it.showingHome && !it.isPrivate } == true &&
        !controller.settings.useTor && controller.topScreen == null && controller.sheet == null
    LaunchedEffect(offer, home) {
        if (offer != null && home && !controller.updateDialogOpen && controller.settings.checkAppUpdates &&
            controller.announcedVersion != offer.release.version && controller.message == null) {
            controller.announcedVersion = offer.release.version
            controller.showMessage("Cookies ${offer.release.version} is available", "Review") {
                controller.updateDialogOpen = true
            }
        }
    }
    if (!controller.updateDialogOpen) return
    var hint by remember(status) { mutableStateOf<String?>(null) }
    val close = { controller.updateDialogOpen = false }
    val busy = status is UpdateState.Downloading || status is UpdateState.Checking
    val detail = when (status) {
        UpdateState.Idle -> "Check GitHub for a stable release of Cookies."
        UpdateState.Checking -> "Checking GitHub for the latest stable release…"
        UpdateState.Current -> "You’re up to date. This phone has Cookies ${BuildConfig.VERSION_NAME}."
        is UpdateState.Problem -> status.message
        is UpdateState.Available -> "Cookies ${status.release.version} is available (${formatBytes(status.release.size)}). Your version is ${BuildConfig.VERSION_NAME}. Download it from GitHub and verify it before installation?"
        is UpdateState.Downloading -> if (status.percent == 100) "Checking the file and its signature…" else "Downloading Cookies ${status.release.version} · ${status.percent}%"
        is UpdateState.Verified -> "Cookies ${status.release.version} matches this app’s signature. Android will ask before installing. If asked, allow Cookies to install apps, return here and tap Install again. You can turn that permission off afterwards."
    }
    AlertDialog(
        onDismissRequest = close,
        containerColor = glassPopupColor(c.raised),
        modifier = Modifier.glassDialog(),
        title = { Text("Cookies updates", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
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
                is UpdateState.Available -> TextButton(onClick = tapped { updater.download() }) { Text("Download") }
                is UpdateState.Verified -> TextButton(onClick = tapped { hint = updater.install(controller.activity) }) { Text("Install") }
                is UpdateState.Problem, UpdateState.Idle -> TextButton(onClick = tapped { updater.checkForUpdate() }) { Text("Check again") }
                else -> TextButton(onClick = close) { Text(if (busy) "Hide" else "Done") }
            }
        },
        dismissButton = {
            when {
                busy -> TextButton(onClick = tapped { updater.cancel(); close() }) { Text("Cancel") }
                status is UpdateState.Verified -> TextButton(onClick = tapped { updater.discard(); close() }) { Text("Discard") }
                status !is UpdateState.Current -> TextButton(onClick = close) { Text("Later") }
                else -> Unit
            }
        },
    )
}
