package app.cookies.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import app.cookies.browser.ui.icons.Icons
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.delay

/** What you can choose yourself about security, on the page "Privacy & security". What's always on isn't listed: there's nothing to do about it there. */
@Composable
internal fun SecurityGroups(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings
    Group(
        "Security",
        note = "What no browser can do: help against an app on this phone that can read the screen, or if you give someone a code yourself. " +
            "Your bank never asks for a password, PIN or code by phone or message.",
    ) {
        SwitchRow("Lock Cookies", "Ask for your fingerprint, face or screen lock when you open it, or come back after a minute", s.appLock, { controller.safety.setAppLock(it) }, Icons.Rounded.Fingerprint)
    }
    // Sites you added with the shield, or took off because Cookies was mistaken about them.
    val chosen = s.siteProtection.filterKeys { !controller.safety.sites.isCertain(it) }.toSortedMap()
    if (chosen.isNotEmpty()) Group("Your choices") {
        chosen.forEach { (site, on) ->
            RowFrame(site, subtitle = if (on) "protected too" else "not a bank", icon = if (on) Icons.Rounded.Lock else Icons.Rounded.LockOpen) {
                RoundIconButton(Icons.Rounded.Close, "Forget this choice", { s.setSiteProtection(site, null); controller.updateSecureWindow() }, tint = c.textTertiary, size = 40.dp, iconSize = 18.dp)
            }
        }
    }
}

/**
 * The lock is off until someone turns it on, and few look for it. So it's offered once: on the home page, when nothing else
 * is going on, and only on a phone that has a screen lock to ask for.
 */
@Composable
internal fun LockOffer(controller: BrowserController) {
    val s = controller.settings
    if (s.appLock || s.lockOffered) return
    val quiet = controller.resumed && controller.current?.showingHome == true && controller.topScreen == null && controller.sheet == null &&
        controller.window == null && controller.message == null && !controller.editingAddress && !controller.updateDialogOpen && controller.importPreview == null
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(quiet) {
        if (!quiet) return@LaunchedEffect
        // Once the home page has come in and lies still.
        delay(LOCK_OFFER_MS)
        show = controller.hasScreenLock()
    }
    if (!show) return
    val c = Cookies.colors
    val no = { s.lockOffered = true; show = false }
    AlertDialog(
        logo = true,
        onDismissRequest = no,
        title = { Text("Lock Cookies?", color = c.text) },
        text = {
            Text(
                "Then only you can open it, and the accounts you\u2019re signed in to. It asks for your fingerprint, face or screen lock when you open it, " +
                    "or come back after a minute. You can change this in Settings, under Privacy & security.",
                color = c.textSecondary,
            )
        },
        confirmButton = { TextButton(onClick = tapped { no(); controller.safety.setAppLock(true) }) { Text("Lock it", color = c.accentStrong) } },
        dismissButton = { TextButton(onClick = tapped { no() }) { Text("Not now", color = c.textSecondary) } },
    )
}

private const val LOCK_OFFER_MS = 1_800L

/** Over everything until your fingerprint, face or screen lock says it's you. Nothing of the browser is drawn under it. */
@Composable
fun LockScreen(controller: BrowserController) {
    val c = Cookies.colors
    LaunchedEffect(controller.safety.asks) { kotlinx.coroutines.delay(250); controller.safety.unlock() }
    Column(
        Modifier.fillMaxSize().ground().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        CookieMark(112.dp, breathing = true)
        Spacer(Modifier.height(28.dp))
        Text("Cookies is locked", style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        AccentPill("Unlock", { controller.safety.unlock() }, icon = Icons.Rounded.Fingerprint)
    }
}
