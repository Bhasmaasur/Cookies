package app.cookies.browser.ui

import app.cookies.browser.tor.TorState
import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.foundation.layout.heightIn
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private data class SettingsFolder(val screen: Screen, val label: String, val icon: ImageVector)

private val folders = listOf(
    listOf(
        SettingsFolder(Screen.SEARCH_SETTINGS, "Search", Icons.Rounded.TravelExplore),
        SettingsFolder(Screen.CUSTOMIZE, "Customize", Icons.Rounded.Palette),
        SettingsFolder(Screen.ACCOUNT_SETTINGS, "Accounts & passwords", Icons.Rounded.Key),
    ),
    listOf(
        SettingsFolder(Screen.PRIVACY_SETTINGS, "Privacy & security", Icons.Rounded.VerifiedUser),
        SettingsFolder(Screen.SHIELD_SETTINGS, "Shields", Icons.Rounded.Security),
    ),
    listOf(
        SettingsFolder(Screen.DOWNLOAD_SETTINGS, "Downloads", Icons.Rounded.Download),
        SettingsFolder(Screen.LIBRARY_SETTINGS, "Library & backup", Icons.Rounded.Bookmarks),
        SettingsFolder(Screen.ABOUT, "About Cookies", Icons.Rounded.Logo),
    ),
)

@Composable
private fun SettingsFolders(controller: BrowserController) {
    folders.forEach { group ->
        Group { group.forEach { f -> LinkRow(f.icon, f.label, null) { controller.open(f.screen) } } }
    }
}

@Composable
fun SettingsScreen(controller: BrowserController, screen: Screen) {
    val title = folders.flatten().firstOrNull { it.screen == screen }?.label ?: ShieldFolder.of(screen)?.title ?: "Settings"
    val c = Cookies.colors
    val s = controller.settings
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val changed = { controller.onSettingsChanged() }

    Page(title, onBack = { controller.closeScreen() }) {
            when (screen) {
                Screen.SETTINGS -> SettingsFolders(controller)
                Screen.SEARCH_SETTINGS -> Group {
                    LinkRow(Icons.Rounded.TravelExplore, "Search engine", s.searchEngine.label) { dialog = "engine" }
                    LinkRow(Icons.Rounded.GridView, "Icons above the keyboard", s.searchRow.size.let { if (it == 0) "Off" else "$it" }) { dialog = "icons" }
                    SwitchRow(
                        "Search suggestions",
                        if (s.searchEngine.suggest == null) "${s.searchEngine.label} doesn't offer suggestions"
                        else "What you type goes to ${s.searchEngine.label} as you type. Never in private tabs or with Tor on",
                        s.searchSuggestions, { s.searchSuggestions = it }, Icons.AutoMirrored.Rounded.ManageSearch, enabled = s.searchEngine.suggest != null,
                    )
                    SwitchRow(
                        "Show history in search", "List your past searches and visited sites when you tap the address bar",
                        s.searchHistory, { s.searchHistory = it }, Icons.Rounded.History,
                    )

                    SwitchRow(
                        "Connect to sites early", "Let Cookies connect to a site as you touch its link or start to search. This can contact a site before you open it. Off in private tabs and Tor.",
                        s.predictConnections, { s.predictConnections = it }, Icons.Rounded.Speed,
                    )
                }
                Screen.ACCOUNT_SETTINGS -> {
                    Group { AccountsSettingsRow(controller) }
                    Group {
                    LinkRow(Icons.Rounded.Key, "Passwords", "${controller.passwords.store.count}") { controller.openPasswords() }
                    if (app.cookies.browser.browser.WebViewFactory.passkeysPossible) SwitchRow(
                        "Passkeys", "Sites can ask your password manager for a passkey", s.passkeys, { controller.setPasskeys(it) }, Icons.Rounded.Fingerprint,
                    )
                    }
                }
                Screen.SHIELD_SETTINGS -> ShieldFolders(controller)
                Screen.PRIVACY_SETTINGS -> {
                    SecurityGroups(controller)
                    Group("Privacy") {
                        SwitchRow("Clear data when closing", "Cookies, cache, site data, history and tabs", s.clearOnExit, { s.clearOnExit = it }, Icons.Rounded.AutoDelete)
                        LinkRow(Icons.Rounded.DeleteOutline, "Clear browsing data now", null) { dialog = "clear" }
                    }
                    Group(
                        "Tor", note = "Opens .onion sites and hides your IP address from the sites you visit. While it's on, every tab and download goes through Tor, " +
                            "so pages load more slowly. For the strongest anonymity, use Tor Browser.",
                    ) {
                        SwitchRow("Browse through Tor", torSubtitle(controller), s.useTor, { controller.setTor(it) }, OnionIcon)
                    }
                }
                Screen.DOWNLOAD_SETTINGS -> {
                    Group {
                    SliderRow(Icons.Rounded.Speed, "Connections per file", "Some servers limit simultaneous connections. Lower this if a download stalls.", s.connectionsPerDownload, 1..32) { s.connectionsPerDownload = it }
                    SliderRow(Icons.Rounded.Layers, "Downloads at the same time", null, s.parallelDownloads, 1..5) { s.parallelDownloads = it }
                    SwitchRow("Only on Wi-Fi", "Downloads wait while you\u2019re on mobile data", s.downloadsOnWifi, { s.downloadsOnWifi = it; controller.downloads.wake() }, Icons.Rounded.Wifi)
                    LinkRow(Icons.Rounded.Gauge, "Speed limit", app.cookies.browser.downloads.Pace.label(s.downloadSpeedLimit)) { dialog = "speed" }
                    SwitchRow("Confirm before downloading", "Lets you rename a file before it starts", s.askBeforeDownload, { s.askBeforeDownload = it }, Icons.Rounded.TaskAlt)
                    }
                    EngineSettings(controller)
                }
                Screen.LIBRARY_SETTINGS -> {
                    Group("Library") {
                        LinkRow(Icons.Rounded.History, "History", null) { controller.open(Screen.HISTORY) }
                        LinkRow(Icons.Rounded.Bookmarks, "Bookmarks", "${controller.bookmarks.items.size}") { controller.open(Screen.BOOKMARKS) }
                    }
                    Group(
                        "Back up & restore",
                        note = "A backup can include names, email addresses, bookmarks, preferences and optional history. Keep it private. It excludes saved passwords, cookies and downloads.",
                    ) {
                        LinkRow(Icons.Rounded.Upload, "Export settings & bookmarks", null) { dialog = "export" }
                        LinkRow(Icons.Rounded.SettingsBackupRestore, "Import from a backup file", null) { controller.importBackup() }
                    }
                }
                Screen.ABOUT -> {
                    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
                    var isDefault by remember { mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true) }
                    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                        isDefault = roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true
                    }

                    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CookieMark(104.dp, breathing = true)
                        Spacer(Modifier.height(18.dp))
                        Text("Cookies", style = MaterialTheme.typography.headlineMedium, color = c.text)
                        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    Group {
                    if (BuildConfig.PLAY_BUILD) {
                        LinkRow(Icons.Rounded.Description, "Privacy policy", null) {
                            controller.openUrl("https://github.com/Bhasmaasur/Cookies/blob/google-play/play/PRIVACY.md", newTab = true)
                        }
                        LinkRow(Icons.Rounded.SystemUpdateAlt, "Updates on Google Play", null) {
                            val page = android.net.Uri.parse("https://play.google.com/store/apps/details?id=" + context.packageName)
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, page).setPackage("com.android.vending")) }
                                .onFailure { controller.openUrl(page.toString(), newTab = true) }
                        }
                    } else AppUpdateSettings(controller)
                    LinkRow(Icons.Rounded.Language, if (isDefault) "Cookies is your default browser" else "Make Cookies your default browser", null) {
                        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) && !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                        } else {
                            runCatching { context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
                        }
                    }
                    LinkRow(Icons.Rounded.Description, "Licences", null) { dialog = "licences" }
                    }
                }
                // Customize has a screen of its own.
                else -> ShieldFolder.of(screen)?.let { ShieldFolderRows(controller, it) { dialog = "sites" } }
            }
    }

    when (dialog) {
        "speed" -> AlertDialog(
            onDismissRequest = { dialog = null }, title = { Text("Speed limit") },
            text = {
                Column {
                    app.cookies.browser.downloads.Pace.CHOICES.forEach { kb ->
                        RowFrame(app.cookies.browser.downloads.Pace.label(kb), Modifier.tap(buzz = Buzz.TICK, scaleTo = 1f) { s.downloadSpeedLimit = kb; controller.downloads.wake(); dialog = null }) {
                            if (kb == s.downloadSpeedLimit) Icon(Icons.Rounded.Check, "Chosen", tint = Cookies.colors.accentStrong, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel") } },
        )
        "licences" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Licences") },
            text = {
                Text("Cookies is free software under the GNU GPL, version 3, with no warranty.\n\n" +
                    "EasyList, EasyPrivacy and Fanboy’s lists (CC BY-SA 3.0), uBlock Origin’s filters and scriptlets and HaGeZi’s lists (GPL-3.0), " +
                    "Peter Lowe’s blocklist (McRae GPL, non-commercial), Brave’s lists (MPL-2.0). The reading view uses Mozilla Readability (Apache-2.0).\n\n" +
                    "Downloads use yt-dlp (Unlicense, with Meriyah under ISC and astring under MIT), FFmpeg (GPL-3.0), " +
                    "Python (PSF License) and QuickJS (MIT), both as packed by youtubedl-android. Tor (BSD).\n\n" +
                    (if (BuildConfig.PLAY_BUILD) "Updates use Google\u2019s Play In-App Update library, under Google\u2019s own terms.\n\n" else "") +
                    "Inter and Source Serif 4 (SIL Open Font License). Icons drawn from Lucide (ISC License).",
                    modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = { TextButton(onClick = tapped { dialog = null }) { Text("Done") } },
        )
        "engine" -> ChoiceDialog(
            "Search engine", SearchEngine.choices.map { it.label }, SearchEngine.choices.indexOf(s.searchEngine),
            onPick = { s.searchEngine = SearchEngine.choices[it]; dialog = null }, onDismiss = { dialog = null },
        )
        "icons" -> SearchIconsSheet(s) { dialog = null }
        "clear" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Clear browsing data?") },
            text = { Text("This removes cookies, site data, cache and history. You'll be signed out of sites. Downloads stay.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = tapped { controller.clearBrowsingData(); dialog = null; controller.showMessage("Browsing data cleared") }) {
                    Text("Clear", color = c.danger)
                }
            },
            dismissButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel", color = c.textSecondary) } },
        )
        "export" -> {
            var withHistory by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Export a backup") },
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
            title = { Text("Shields down on") },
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

/** A row that leads somewhere; [value] says how things stand there. */
@Composable
internal fun LinkRow(icon: ImageVector, title: String, value: String?, onClick: () -> Unit) {
    val c = Cookies.colors
    RowFrame(title, Modifier.appearIn().tap(onClick = onClick, scaleTo = 1f), icon = icon) {
        if (value != null) Text(value, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary, maxLines = 1)
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SliderRow(icon: ImageVector, title: String, subtitle: String?, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val buzzer = LocalBuzzer.current
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        RowFrame(title, subtitle = subtitle, icon = icon) { Text(v.roundToInt().toString(), style = MaterialTheme.typography.titleMedium, color = Cookies.colors.textSecondary) }
        GlassSlider(
            v, { n -> if (n.roundToInt() != v.roundToInt()) buzzer.buzz(Buzz.SEGMENT); v = n }, range.first.toFloat()..range.last.toFloat(),
            Modifier.padding(horizontal = 18.dp), steps = range.last - range.first - 1, onDone = { onChange(v.roundToInt()) },
        )
    }
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Cookies.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).tap(buzz = Buzz.TICK, scaleTo = 1f) { onPick(i) }.heightIn(min = 46.dp).padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = if (i == selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                        if (i == selected) Icon(Icons.Rounded.Check, "Chosen", tint = c.accentStrong, modifier = Modifier.size(20.dp))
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
