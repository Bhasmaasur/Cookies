package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.security.SafetyCheck
import app.cookies.browser.ui.theme.Cookies

/** Settings > Security: whether this phone is ready for banking, and the protection for important sites. */
@Composable
fun SecurityScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings
    val context = LocalContext.current
    // Google's list answers a moment later.
    var google by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { SafetyCheck.askSafeBrowsing(context) { google = it } }
    val lists = controller.shields.ready to s.filtersUpdatedAt
    val items = remember(google, lists, s.httpsUpgrade, s.protectImportant, s.warnLookalikes) { SafetyCheck.run(controller, google) }
    val bad = items.count { !it.ok }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("Security", onBack = { controller.closeScreen() })
        Column(Modifier.weight(1f).elastic().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(c.surface).padding(vertical = 16.dp)) {
                Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(if (bad == 0) c.accentSoft else c.danger.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(if (bad == 0) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe, null, tint = if (bad == 0) c.accent else c.danger, modifier = Modifier.size(25.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(if (bad == 0) "Device checks passed" else if (bad == 1) "One thing to fix" else "$bad things to fix", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text("Device settings only. Always check the site address.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                // What needs you comes first.
                items.sortedBy { it.ok }.forEach { i ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (i.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error, if (i.ok) "Good" else "Needs attention",
                            tint = if (i.ok) c.accent else c.danger, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(i.title, style = MaterialTheme.typography.bodyLarge, color = c.text)
                            Text(i.detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        if (i.fix != null) { Spacer(Modifier.width(8.dp)); QuietPill(i.fix, { i.action?.invoke() }) }
                    }
                }
            }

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
