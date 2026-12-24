package app.cookies.browser.ui

import androidx.compose.material.icons.rounded.Security
import app.cookies.browser.tor.TorState
import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cookies.browser.BuildConfig
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.roundToInt

private data class SettingsFolder(val screen: Screen, val label: String, val icon: ImageVector)

private val folders = listOf(
    listOf(
        SettingsFolder(Screen.SEARCH_SETTINGS, "Search", Icons.Rounded.TravelExplore),
        SettingsFolder(Screen.CUSTOMIZE, "Customize", Icons.Rounded.Palette),
        SettingsFolder(Screen.ACCOUNT_SETTINGS, "Accounts & passwords", Icons.Rounded.Key),
    ),
    listOf(
        SettingsFolder(Screen.SECURITY, "Security", Icons.Rounded.VerifiedUser),
        SettingsFolder(Screen.PRIVACY_SETTINGS, "Privacy & Tor", Icons.Rounded.PrivacyTip),
        SettingsFolder(Screen.SHIELD_SETTINGS, "Shields", Icons.Rounded.Security),
    ),
    listOf(
        SettingsFolder(Screen.DOWNLOAD_SETTINGS, "Downloads", Icons.Rounded.Download),
        SettingsFolder(Screen.LIBRARY_SETTINGS, "Library & backup", Icons.Rounded.Bookmarks),
        SettingsFolder(Screen.ABOUT, "About Cookies", Icons.Rounded.Cookie),
    ),
)

@Composable
private fun SettingsFolders(controller: BrowserController) {
    val c = Cookies.colors
    folders.forEach { group ->
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(20.dp)).background(c.surface),
        ) {
            group.forEachIndexed { index, folder ->
                if (index > 0) Hairline(Modifier.padding(start = 58.dp, end = 18.dp))
                LinkRow(folder.icon, folder.label, null) { controller.open(folder.screen) }
            }
        }
    }
}

@Composable
fun SettingsScreen(controller: BrowserController, screen: Screen) {
    val title = folders.flatten().firstOrNull { it.screen == screen }?.label ?: "Settings"
    val c = Cookies.colors
    val s = controller.settings
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val changed = { controller.onSettingsChanged() }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar(title, onBack = { controller.closeScreen() })
        Column(Modifier.weight(1f).elastic().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            when (screen) {
                Screen.SETTINGS -> SettingsFolders(controller)
                Screen.SEARCH_SETTINGS -> {
                    LinkRow(Icons.Rounded.TravelExplore, "Search engine", s.searchEngine.label) { dialog = "engine" }
                    SwitchRow(
                        "Search suggestions",
                        if (s.searchEngine.suggest == null) "${s.searchEngine.label} doesn't offer suggestions"
                        else "What you type goes to ${s.searchEngine.label} as you type. Never in private tabs or with Tor on",
                        s.searchSuggestions, { s.searchSuggestions = it }, Icons.AutoMirrored.Rounded.ManageSearch, enabled = s.searchEngine.suggest != null,
                    )

                    SwitchRow(
                        "Connect to sites early", "Let Cookies connect early and let sites preload pages. This can contact a site before you open it. Off in private tabs and Tor.",
                        s.predictConnections, { s.predictConnections = it; controller.refreshWebViews() }, Icons.Rounded.Speed,
                    )
                }
                Screen.ACCOUNT_SETTINGS -> {
                    AccountsSettingsRow(controller)
                    LinkRow(Icons.Rounded.Key, "Passwords", "${controller.passwords.store.count}") { controller.openPasswords() }
                }
                Screen.SHIELD_SETTINGS -> {
                    SwitchRow("Block ads & trackers", "uBlock Origin's filter lists, EasyList and EasyPrivacy", s.blockAds, { s.blockAds = it; changed() }, Icons.Rounded.Block)
                    SwitchRow("Hide ad leftovers", "Clears the empty boxes ads leave behind", s.hideAdLeftovers, { s.hideAdLeftovers = it; changed() }, Icons.Rounded.VisibilityOff, enabled = s.blockAds)
                    SwitchRow(
                        "Hide cookie notices & pop-ups", "uBlock Origin's Cookie Notices and Annoyances lists",
                        s.blockAnnoyances, { s.blockAnnoyances = it; controller.shields.reload() }, Icons.Rounded.Cookie, enabled = s.blockAds,
                    )
                    SwitchRow(
                        "Get past ad-blocker walls", "Closes requests to turn off your ad blocker, and hides it from sites that check",
                        s.passAdWalls, { s.passAdWalls = it; changed() }, Icons.Rounded.LockOpen, enabled = s.blockAds,
                    )
                    SwitchRow("Upgrade to HTTPS", "Opens the encrypted address, and asks before opening a site that has none", s.httpsUpgrade, { s.httpsUpgrade = it; changed() }, Icons.Rounded.Https)
                    SwitchRow("Block third-party cookies", "Stops cookies that follow you across sites", s.blockThirdPartyCookies, { s.blockThirdPartyCookies = it; changed() }, Icons.Rounded.Cookie)
                    SwitchRow("Fingerprint guard", "Adds noise to canvas and audio, hides hardware details", s.fingerprintGuard, { s.fingerprintGuard = it; changed() }, Icons.Rounded.Fingerprint, enabled = s.blockAds)
                    SwitchRow("Block pop-ups", "Only windows you tap to open are allowed", s.blockPopups, { s.blockPopups = it }, Icons.Rounded.WebAsset)
                    SwitchRow("Global Privacy Control", "Tells sites not to sell or share your data", s.globalPrivacyControl, { s.globalPrivacyControl = it; changed() }, Icons.Rounded.Policy)
                    if (s.shieldsOffHosts.isNotEmpty()) {
                        LinkRow(Icons.Rounded.RemoveModerator, "Sites with Shields down", "${s.shieldsOffHosts.size}") { dialog = "sites" }
                    }
                    FilterListsRow(controller)
                }
                Screen.PRIVACY_SETTINGS -> {
                    SectionLabel("Privacy")
                    SwitchRow("Clear data when closing", "Cookies, cache, site data, history and tabs", s.clearOnExit, { s.clearOnExit = it }, Icons.Rounded.AutoDelete)
                    LinkRow(Icons.Rounded.DeleteOutline, "Clear browsing data now", null) { dialog = "clear" }

                    SectionLabel("Tor")
                    SwitchRow(
                        "Browse through Tor", torSubtitle(controller),
                        s.useTor, { controller.setTor(it) }, OnionIcon,
                    )
                    Text(
                        "Opens .onion sites and hides your IP address from the sites you visit. While it's on, every tab and download goes through Tor, " +
                            "so pages load more slowly. For the strongest anonymity, use Tor Browser.",
                        style = MaterialTheme.typography.bodySmall, color = c.textTertiary,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    )
                }
                Screen.DOWNLOAD_SETTINGS -> {
                    SliderRow(Icons.Rounded.Speed, "Connections per file", "Some servers limit simultaneous connections. Lower this if a download stalls.", s.connectionsPerDownload, 1..32) { s.connectionsPerDownload = it }
                    SliderRow(Icons.Rounded.Layers, "Downloads at the same time", null, s.parallelDownloads, 1..5) { s.parallelDownloads = it }
                    SwitchRow("Confirm before downloading", "Lets you rename a file before it starts", s.askBeforeDownload, { s.askBeforeDownload = it }, Icons.Rounded.TaskAlt)
                    Text(
                        "Download engine · yt-dlp ${remember(controller) { controller.app.site.version() }}\nIncluded with signed Cookies updates.",
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    )
                }
                Screen.LIBRARY_SETTINGS -> {
                    SectionLabel("Library")
                    LinkRow(Icons.Rounded.History, "History", null) { controller.open(Screen.HISTORY) }
                    LinkRow(Icons.Rounded.Bookmarks, "Bookmarks", "${controller.bookmarks.items.size}") { controller.open(Screen.BOOKMARKS) }

                    SectionLabel("Back up & restore")
                    LinkRow(Icons.Rounded.Upload, "Export settings & bookmarks", null) { dialog = "export" }
                    LinkRow(Icons.Rounded.SettingsBackupRestore, "Import from a backup file", null) { controller.importBackup() }
                    Text(
                        "A backup can include names, email addresses, bookmarks, preferences and optional history. Keep it private. It excludes saved passwords, cookies and downloads.",
                        style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                Screen.ABOUT -> {
                    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
                    var isDefault by remember { mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true) }
                    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                        isDefault = roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true
                    }

                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CookieMark(40.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Cookies", style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text("Version ${app.cookies.browser.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                    }
                    AppUpdateSettings(controller)
                    LinkRow(Icons.Rounded.Language, if (isDefault) "Cookies is your default browser" else "Make Cookies your default browser", null) {
                        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) && !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                        } else {
                            runCatching { context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                        CookieMark(22.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                "History stays on this phone unless you export it. Sites and enabled services receive network requests. " +
                                    "App update checks contact GitHub without your browsing cookies. " +
                                    "Cookies is free software under the GNU GPL, version 3, with no warranty. " +
                                    "Ad and tracker blocking uses EasyList and EasyPrivacy (CC BY-SA 3.0), uBlock filters and HaGeZi’s lists (GPL-3.0), and Peter Lowe’s blocklist (McRae GPL, non-commercial). " +
                                    "Type: Source Serif 4 and DM Sans (SIL Open Font License).",
                                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                            )
                        }
                    }
                }
                else -> Unit // Customize and Security have their own screens.
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (dialog) {
        "engine" -> ChoiceDialog(
            "Search engine", SearchEngine.entries.map { it.label }, SearchEngine.entries.indexOf(s.searchEngine),
            onPick = { s.searchEngine = SearchEngine.entries[it]; dialog = null }, onDismiss = { dialog = null },
        )
        "clear" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = glassPopupColor(c.raised),
            modifier = Modifier.glassDialog(),
            title = { Text("Clear browsing data?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("This removes cookies, site data, cache and history. You'll be signed out of sites. Downloads stay.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = tapped { controller.clearBrowsingData(); dialog = null; controller.showMessage("Browsing data cleared") }) {
                    Text("Clear", color = c.danger, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel", color = c.textSecondary, style = MaterialTheme.typography.labelLarge) } },
        )
        "export" -> {
            var withHistory by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                containerColor = glassPopupColor(c.raised),
                modifier = Modifier.glassDialog(),
                title = { Text("Export a backup", style = MaterialTheme.typography.headlineSmall) },
                text = {
                    Column {
                        Text("Saves one file you can import on another phone or after reinstalling Cookies.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        CheckRow("Include browsing history", withHistory) { withHistory = it }
                    }
                },
                confirmButton = { TextButton(onClick = tapped { dialog = null; controller.exportBackup(withHistory) }) { Text("Choose where to save", color = c.accentStrong) } },
                dismissButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel", color = c.textSecondary) } },
            )
        }
        "sites" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = glassPopupColor(c.raised),
            modifier = Modifier.glassDialog(),
            title = { Text("Shields down on", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column {
                    s.shieldsOffHosts.sorted().forEach { host ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(host, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                            TextButton(onClick = tapped { s.setShields(host, true); changed() }) { Text("Turn on", color = c.accentStrong) }
                        }
                    }
                    if (s.shieldsOffHosts.isEmpty()) Text("Shields are up everywhere.", color = c.textSecondary)
                }
            },
            confirmButton = { TextButton(onClick = tapped { dialog = null }) { Text("Done", color = c.accentStrong) } },
        )
    }
}

@Composable
internal fun LinkRow(icon: ImageVector, title: String, value: String?, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().appearIn().tap(onClick = onClick, scaleTo = ROW_PRESS).padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SliderRow(icon: ImageVector, title: String, subtitle: String?, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val c = Cookies.colors
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Text(
                v.roundToInt().toString(), style = MaterialTheme.typography.titleMedium, color = c.accentStrong,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.accentSoft).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        val buzzer = LocalBuzzer.current
        Slider(
            value = v,
            onValueChange = { n -> if (n.roundToInt() != v.roundToInt()) buzzer.buzz(Buzz.SEGMENT); v = n },
            onValueChangeFinished = { onChange(v.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(), steps = range.last - range.first - 1,
            colors = SliderDefaults.colors(
                thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface,
                activeTickColor = c.onAccent.copy(alpha = 0.5f), inactiveTickColor = c.textTertiary.copy(alpha = 0.4f),
            ),
            modifier = Modifier.padding(start = 38.dp),
        )
    }
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Cookies.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassPopupColor(c.raised),
        modifier = Modifier.glassDialog(),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column {
                options.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tap(buzz = Buzz.TICK) { onPick(i) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = tapped(Buzz.TICK) { onPick(i) }, colors = RadioButtonDefaults.colors(selectedColor = c.accent))
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = tapped(action = onDismiss)) { Text("Done", color = c.accentStrong) } },
    )
}

/** One line on what Tor is doing right now. */
fun torSubtitle(controller: BrowserController): String {
    val t = controller.tor
    return when {
        !t.enabled && t.state == TorState.FAILED -> t.problem ?: "Couldn't connect"
        !t.enabled -> "Off \u00b7 needed for .onion sites"
        t.state == TorState.ON -> "Connected"
        t.state == TorState.STARTING -> "Connecting\u2026 ${t.progress}%"
        t.state == TorState.FAILED -> t.problem ?: "Couldn't connect"
        else -> "Starting\u2026"
    }
}
