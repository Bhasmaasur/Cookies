package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.ui.theme.Cookies

/** Protection for important sites and access to the browser. */
@Composable
fun SecurityScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("Security", onBack = { controller.closeScreen() })
        Column(Modifier.weight(1f).elastic().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            SectionLabel("Banking and important sites")
            SwitchRow(
                "Extra protection", "Require HTTPS, limit history to the site address and ask for your screen lock before filling a password. Cookies tries to clear session cookies on close. Sign out on the site too.",
                s.protectImportant, { s.protectImportant = it; controller.onSettingsChanged(); controller.updateSecureWindow() }, Icons.Rounded.Security,
            )
            SwitchRow("Block screenshots there", "Also screen recording, and the picture in the recent apps", s.blockScreenshots,
                { s.blockScreenshots = it; controller.updateSecureWindow() }, Icons.Rounded.NoPhotography, enabled = s.protectImportant)
            SwitchRow("Warn about fake copies", "Addresses that imitate a bank\u2019s, or a site you have a password for", s.warnLookalikes, { s.warnLookalikes = it }, Icons.Rounded.GppMaybe)
            Text(
                "On by itself for banks, payment, investing, tax and password sites Cookies knows or recognises. For any other site, open it, tap the shield and turn on Extra protection.",
                style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp),
            )
            s.siteProtection.toSortedMap().forEach { (site, on) ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (on) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(18.dp))
                    Text(site, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                    Text(if (on) "added" else "off", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    RoundIconButton(Icons.Rounded.Close, "Forget this choice", { s.setSiteProtection(site, null); controller.updateSecureWindow() }, tint = c.textTertiary, size = 40.dp, iconSize = 18.dp)
                }
            }

            SectionLabel("Cookies itself")
            SwitchRow("Lock Cookies", "Ask for your fingerprint, face or screen lock when you open it, or come back after a minute", s.appLock, { controller.safety.setAppLock(it) }, Icons.Rounded.Fingerprint)

            Text(
                "What no browser can do: help against an app on this phone that can read the screen, or if you give someone a code yourself. " +
                    "Your bank never asks for a password, PIN or code by phone or message.",
                style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Over everything until your fingerprint, face or screen lock says it's you. Nothing of the browser is drawn under it. */
@Composable
fun LockScreen(controller: BrowserController) {
    val c = Cookies.colors
    LaunchedEffect(controller.safety.asks) { kotlinx.coroutines.delay(250); controller.safety.unlock() }
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        CookieMark(72.dp)
        Spacer(Modifier.height(22.dp))
        Text("Cookies is locked", style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        AccentPill("Unlock", { controller.safety.unlock() }, icon = Icons.Rounded.Fingerprint)
    }
}
