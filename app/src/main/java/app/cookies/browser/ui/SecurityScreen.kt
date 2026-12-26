package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import app.cookies.browser.ui.icons.Icons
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
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.delay

/** Protection for important sites and access to the browser. */
@Composable
fun SecurityScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings

    Page("Security", onBack = { controller.closeScreen() }) {
        Column(
            Modifier.padding(start = PageMargin, end = PageMargin, bottom = 20.dp).fillMaxWidth().clip(CardShape).background(c.surface).padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(64.dp).filled(androidx.compose.foundation.shape.CircleShape, androidx.compose.ui.graphics.Color(0xFF2DB457)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.VerifiedUser, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Always protected", style = MaterialTheme.typography.titleLarge, color = c.text)
            Text(
                "Banks, payment, tax and password sites open encrypted only, can\u2019t be captured in screenshots, and only their address stays in your history. " +
                    "An address that imitates one is stopped with a warning. This is always on.",
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
            )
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
        Group(
            "Cookies itself",
            note = "What no browser can do: help against an app on this phone that can read the screen, or if you give someone a code yourself. " +
                "Your bank never asks for a password, PIN or code by phone or message.",
        ) {
            SwitchRow("Lock Cookies", "Ask for your fingerprint, face or screen lock when you open it, or come back after a minute", s.appLock, { controller.safety.setAppLock(it) }, Icons.Rounded.Fingerprint)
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
        CookieMark(112.dp, breathing = true)
        Spacer(Modifier.height(28.dp))
        Text("Cookies is locked", style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        AccentPill("Unlock", { controller.safety.unlock() }, icon = Icons.Rounded.Fingerprint)
    }
}
