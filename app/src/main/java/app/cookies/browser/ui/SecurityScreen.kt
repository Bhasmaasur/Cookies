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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.VerifiedUser, null, tint = c.accentStrong, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Always protected", style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(
                        "Banks, payment, tax and password sites open encrypted only, can\u2019t be captured in screenshots, and only their address stays in your history. " +
                            "An address that imitates one is stopped with a warning. This is always on.",
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            // Sites you added with the shield, or took off because Cookies was mistaken about them.
            val chosen = s.siteProtection.filterKeys { !controller.safety.sites.isCertain(it) }.toSortedMap()
            if (chosen.isNotEmpty()) SectionLabel("Your choices")
            chosen.forEach { (site, on) ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (on) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(18.dp))
                    Text(site, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                    Text(if (on) "protected too" else "not a bank", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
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
