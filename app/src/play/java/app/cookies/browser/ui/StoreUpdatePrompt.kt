package app.cookies.browser.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalWindowInfo
import app.cookies.browser.BrowserController
import app.cookies.browser.downloads.DownloadStatus
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.updates.PlayUpdates
import app.cookies.browser.updates.StoreUpdate
import app.cookies.browser.updates.UpdateTiming
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * A newer version on Google Play. Google Play's popup asks first, at a quiet moment; once the download is there, Cookies asks
 * to restart. "No thanks" and "Later" hold for a day. With Tor on or a private tab in front Google Play isn't asked at all: it
 * would look over the ordinary connection, and so learn that Cookies is in use.
 */
@Composable
internal fun StoreUpdatePrompt(controller: BrowserController) {
    val settings = controller.settings
    val updates = remember { PlayUpdates(PlayUpdates.manager(controller.app)) }
    DisposableEffect(updates) { updates.start(); onDispose { updates.stop() } }

    val may = updatesMayAsk(controller)
    LaunchedEffect(may) {
        if (!may) return@LaunchedEffect
        delay(FIRST_LOOK_MS) // The first screen goes first.
        while (true) { updates.look(); delay(PlayUpdates.LOOK_AGAIN_MS) }
    }

    val state = updates.state
    val question = when (state) {
        is StoreUpdate.Offered -> "play ${updates.code}"
        StoreUpdate.Ready -> "play ${updates.code} ready"
        else -> null
    }
    fun asked(question: String) { settings.deferredUpdateVersion = question; settings.deferredUpdateAt = System.currentTimeMillis() }

    // (What was answered, Google Play tells by itself: see PlayUpdates.)
    val answer = rememberLauncherForActivityResult(StartIntentSenderForResult()) { }
    val quiet = may && quietForUpdates(controller)
    val window = LocalWindowInfo.current
    var restart by remember(question, quiet) { mutableStateOf(false) }
    LaunchedEffect(state, question, quiet, settings.deferredUpdateVersion, settings.deferredUpdateAt) {
        if (question == null || !quiet) return@LaunchedEffect
        delay(UpdateTiming.untilReminder(question, settings.deferredUpdateVersion, settings.deferredUpdateAt, System.currentTimeMillis()))
        // A restart would cut off what's being fetched or sent.
        while (state == StoreUpdate.Ready && fetching(controller)) delay(5_000L)
        delay(350L) // Let the screen settle before placing a button under a finger.
        snapshotFlow { window.isWindowFocused }.first { it } // Another question is open.
        if (state is StoreUpdate.Offered) { asked(question); updates.ask(answer) } else restart = true
    }

    LaunchedEffect(updates.news, quiet) {
        val news = updates.news
        if (news == null || !quiet) return@LaunchedEffect
        updates.told()
        when (news) {
            PlayUpdates.News.STARTED -> controller.showMessage("Downloading the update. You can go on browsing.")
            PlayUpdates.News.FAILED -> controller.showMessage("The update didn\u2019t work out", "Google Play") { openOnGooglePlay(controller) }
        }
    }

    if (!restart || question == null) return
    val c = Cookies.colors
    val later = { asked(question); restart = false }
    val tabsReturn = settings.restoreTabs && !settings.clearOnExit
    AlertDialog(
        logo = true,
        onDismissRequest = later,
        title = { Text("Update ready", color = c.text) },
        text = {
            Text(
                when {
                    !tabsReturn -> "Cookies restarts to finish it. Your open tabs will be closed."
                    controller.tabs.any { it.isPrivate } -> "Cookies restarts to finish it. Your tabs come back, private ones don\u2019t."
                    else -> "Cookies restarts to finish it. Your tabs come back."
                },
                color = c.textSecondary,
            )
        },
        confirmButton = { TextButton(onClick = tapped { later(); updates.restart() }) { Text("Restart", color = c.accentStrong) } },
        dismissButton = { TextButton(onClick = tapped { later() }) { Text("Later", color = c.textSecondary) } },
    )
}

private const val FIRST_LOOK_MS = 1_500L

private fun fetching(controller: BrowserController) =
    controller.app.uploads.active || controller.downloads.items.any { it.isActive || it.status == DownloadStatus.QUEUED }

private fun openOnGooglePlay(controller: BrowserController) {
    val page = Uri.parse("https://play.google.com/store/apps/details?id=" + controller.app.packageName)
    runCatching { controller.activity.startActivity(Intent(Intent.ACTION_VIEW, page).setPackage("com.android.vending")) }
        .onFailure { controller.openUrl(page.toString(), newTab = true) }
}
