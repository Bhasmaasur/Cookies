package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.shields.OwnRules
import app.cookies.browser.shields.Topic
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.launch

/** What Shields does, in folders by what it's for. Each opens on a page of its own. */
internal enum class ShieldFolder(val screen: Screen, val title: String) {
    ADS(Screen.SHIELD_ADS, "Ad & tracker blocking"),
    BOXES(Screen.SHIELD_BOXES, "Pop-up & banner blocking"),
    DISTRACTIONS(Screen.SHIELD_DISTRACTIONS, "Hide distractions"),
    PRIVACY(Screen.SHIELD_PRIVACY, "Privacy protection"),
    LANGUAGES(Screen.SHIELD_LANGUAGES, "Ad lists by language"),
    OWN(Screen.SHIELD_OWN, "Your rules & lists");

    companion object { fun of(screen: Screen) = entries.firstOrNull { it.screen == screen } }
}

private fun topics(vararg ids: String) = Topic.KINDS.filter { it.id in ids }
private val BOXES = topics("app-banners", "newsletter", "chat")
private val DISTRACTIONS = topics("yt-shorts", "yt-suggestions", "ai", "social")

private fun howMany(vararg switches: Boolean): String = switches.count { it }.let { n -> when (n) { 0 -> "Off"; switches.size -> "All on"; else -> "$n of ${switches.size} on" } }

/** Everything that has to do with blocking, in one place. */
@Composable
internal fun ShieldFolders(controller: BrowserController) {
    val s = controller.settings
    val on = controller.shields.topics().map { it.id }.toSet()
    val spoken = Topic.REGIONS.count { it.id in on }
    val hidden = remember(s.ownRules) { OwnRules.parts(s.ownRules).count { it.on } }
    @Composable fun folder(f: ShieldFolder, holds: String, state: String?, picture: @Composable () -> Unit) = Folder(f.title, holds, state, { controller.open(f.screen) }, picture)

    folder(ShieldFolder.ADS, "Ads, trackers and ad-blocker walls", if (!s.blockAds) "Off" else howMany(s.blockAds, s.hideAdLeftovers, s.passAdWalls)) {
        FolderIcons(listOf(Icons.Rounded.Block, Icons.Rounded.VisibilityOff, Icons.Rounded.LockOpen))
    }
    folder(
        ShieldFolder.BOXES, "Also cookie notices, chat bubbles and newsletters",
        howMany(s.blockPopups, s.blockAds && s.blockAnnoyances, *BOXES.map { s.blockAds && it.id in on }.toBooleanArray()),
    ) { FolderIcons(listOf(Icons.Rounded.WebAsset, Icons.Rounded.Cookie, Icons.Rounded.Android, Icons.Rounded.AlternateEmail)) }
    folder(ShieldFolder.DISTRACTIONS, "YouTube Shorts, AI answers and share buttons", howMany(*DISTRACTIONS.map { s.blockAds && it.id in on }.toBooleanArray())) {
        FolderIcons(listOf(Icons.Rounded.Movie, Icons.Rounded.PlaylistPlay, Icons.Rounded.AutoAwesome, Icons.Rounded.Share))
    }
    folder(
        ShieldFolder.PRIVACY, "HTTPS, third-party cookies and fingerprinting",
        howMany(s.httpsUpgrade, s.blockThirdPartyCookies, s.blockAds && s.fingerprintGuard, s.globalPrivacyControl),
    ) { FolderIcons(listOf(Icons.Rounded.Https, Icons.Rounded.Cookie, Icons.Rounded.Fingerprint, Icons.Rounded.Policy)) }
    folder(ShieldFolder.LANGUAGES, "For ads on sites in other languages", when { !s.blockAds || spoken == 0 -> "Off"; spoken == Topic.REGIONS.size -> "All on"; else -> "$spoken on" }) {
        FolderLetters(listOf("\u0905" to Color(0xFFF08A1A), "A" to Color(0xFF1A7CF5), "\u6587" to Color(0xFFE8427C), "\u0639" to Color(0xFF2DB457)))
    }
    folder(ShieldFolder.OWN, "Parts you hid and lists you added", (hidden + controller.shields.ownLists().size).takeIf { it > 0 }?.toString()) {
        FolderIcons(listOf(Icons.Rounded.Pick, Icons.Rounded.Link, Icons.Rounded.Add))
    }
    Group { FilterListsRow(controller) }
}

/** What's in one of them. */
@Composable
internal fun ShieldFolderRows(controller: BrowserController, folder: ShieldFolder, onSites: () -> Unit) {
    val s = controller.settings
    val sh = controller.shields
    val changed = { controller.onSettingsChanged() }
    val on = sh.topics().map { it.id }.toSet()
    when (folder) {
        ShieldFolder.ADS -> Group {
            SwitchRow("Block ads & trackers", "uBlock Origin's filter lists, EasyList and EasyPrivacy", s.blockAds, { s.blockAds = it; changed() }, Icons.Rounded.Block)
            SwitchRow("Hide ad leftovers", "Clears the empty boxes ads leave behind", s.hideAdLeftovers, { s.hideAdLeftovers = it; changed() }, Icons.Rounded.VisibilityOff, enabled = s.blockAds)
            SwitchRow(
                "Get past ad-blocker walls", "Closes requests to turn off your ad blocker, and hides it from sites that check",
                s.passAdWalls, { s.passAdWalls = it; changed() }, Icons.Rounded.LockOpen, enabled = s.blockAds,
            )
        }
        ShieldFolder.BOXES -> Group {
            SwitchRow("Block pop-ups", "Only windows you tap to open are allowed", s.blockPopups, { s.blockPopups = it }, Icons.Rounded.WebAsset)
            SwitchRow(
                "Hide cookie notices & pop-ups", "The Cookie Notices and Annoyances lists of uBlock Origin and EasyList",
                s.blockAnnoyances, { s.blockAnnoyances = it; sh.reload() }, Icons.Rounded.Cookie, enabled = s.blockAds,
            )
            BOXES.forEach { t -> TopicRow(controller, t, t.id in on) }
        }
        ShieldFolder.DISTRACTIONS -> Group { DISTRACTIONS.forEach { t -> TopicRow(controller, t, t.id in on) } }
        ShieldFolder.PRIVACY -> Group {
            SwitchRow("Upgrade to HTTPS", "Opens the encrypted address, and asks before opening a site that has none", s.httpsUpgrade, { s.httpsUpgrade = it; changed() }, Icons.Rounded.Https)
            SwitchRow("Block third-party cookies", "Stops cookies that follow you across sites", s.blockThirdPartyCookies, { s.blockThirdPartyCookies = it; changed() }, Icons.Rounded.Cookie)
            SwitchRow("Fingerprint guard", "Adds noise to canvas and audio, hides hardware details", s.fingerprintGuard, { s.fingerprintGuard = it; changed() }, Icons.Rounded.Fingerprint, enabled = s.blockAds)
            SwitchRow("Global Privacy Control", "Tells sites not to sell or share your data", s.globalPrivacyControl, { s.globalPrivacyControl = it; changed() }, Icons.Rounded.Policy)
        }
        ShieldFolder.LANGUAGES -> {
            // Those in use first, as they were when you came: a row doesn't run away from under your finger.
            val rows = remember { Topic.REGIONS.sortedByDescending { it.id in on } }
            Group(
                inset = 16.dp,
                note = "For ads on sites in these languages. The ones for your phone\u2019s languages and country are on by themselves. Each takes a little memory, so leave off what you don\u2019t need.",
            ) { rows.forEach { t -> TopicRow(controller, t, t.id in on) } }
        }
        ShieldFolder.OWN -> OwnRows(controller, onSites)
    }
}

@Composable
private fun OwnRows(controller: BrowserController, onSites: () -> Unit) {
    val c = Cookies.colors
    val s = controller.settings
    val sh = controller.shields
    val own = sh.ownLists()
    val hidden = remember(s.ownRules) { OwnRules.parts(s.ownRules).count { it.on } }
    var dialog by remember { mutableStateOf<String?>(null) }
    Group {
        LinkRow(Icons.Rounded.Pick, "Hidden by you", hidden.takeIf { it > 0 }?.toString()) { controller.open(Screen.HIDDEN) }
        if (s.shieldsOffHosts.isNotEmpty()) LinkRow(Icons.Rounded.RemoveModerator, "Sites with Shields down", "${s.shieldsOffHosts.size}", onSites)
    }
    Group(if (own.isEmpty()) null else "Filter lists you added") {
        own.forEach { l -> SwitchRow(l.label, null, l.on, { sh.setOwnList(l, it) }, Icons.Rounded.Link) }
        RowFrame("Add a filter list", Modifier.tap(scaleTo = 1f) { dialog = "add" }, icon = Icons.Rounded.Add, color = c.accentStrong)
        if (own.isNotEmpty()) RowFrame("Remove a list", Modifier.tap(scaleTo = 1f) { dialog = "remove" }, icon = Icons.Rounded.DeleteOutline)
    }
    when (dialog) {
        "add" -> AddListDialog(controller) { dialog = null }
        "remove" -> AlertDialog(
            onDismissRequest = { dialog = null }, title = { Text("Remove a list") },
            text = { Column { own.forEach { l -> RowFrame(l.label, Modifier.tap(scaleTo = 1f) { sh.removeOwnList(l); if (sh.ownLists().isEmpty()) dialog = null }) { Text("Remove", style = MaterialTheme.typography.bodyMedium, color = c.danger) } } } },
            confirmButton = { TextButton(onClick = tapped { dialog = null }) { Text("Done") } },
        )
    }
}

@Composable
private fun TopicRow(controller: BrowserController, t: Topic, on: Boolean) =
    SwitchRow(t.title, t.detail, on, { controller.shields.setTopic(t, it) }, if (t.isRegional) null else iconOf(t.id), enabled = controller.settings.blockAds)

private fun iconOf(id: String) = when (id) {
    "app-banners" -> Icons.Rounded.Android
    "yt-shorts" -> Icons.Rounded.Movie
    "yt-suggestions" -> Icons.Rounded.PlaylistPlay
    "ai" -> Icons.Rounded.AutoAwesome
    "chat" -> Icons.Rounded.FormatQuote
    "newsletter" -> Icons.Rounded.AlternateEmail
    else -> Icons.Rounded.Share
}

/** Your rules as text, as uBlock Origin writes them: what "Hide something" made is in here too. */
@Composable
private fun RulesDialog(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val before = remember { controller.settings.ownRules }
    var text by remember { mutableStateOf(before) }
    AlertDialog(
        onDismissRequest = close, title = { Text("Your rules") },
        text = {
            Column {
                Text("One to a line. \u201cexample.com##.box\u201d hides a part of a site, \u201c||example.com^\u201d blocks one, \u201c@@||example.com^\u201d lets it through.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                BasicTextField(
                    text, { text = it }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.text, fontFamily = FontFamily.Monospace), cursorBrush = SolidColor(c.accentStrong),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.fill).heightIn(min = 140.dp, max = 300.dp).padding(14.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = tapped { if (text != before) { controller.shields.setOwnRules(text); controller.showMessage("Your rules are in use") }; close() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = tapped(action = close)) { Text("Cancel", color = c.textSecondary) } },
    )
}

@Composable
private fun AddListDialog(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = close, title = { Text("Add a filter list") },
        text = {
            Column {
                Text("The address of a list for uBlock Origin or Adblock Plus. Only add lists from people you trust: a list can block or hide anything on any site.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                Box(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.fill).padding(14.dp)) {
                    if (text.isEmpty()) Text("https://", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
                    BasicTextField(
                        text, { text = it; problem = null }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.accentStrong),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank() && !busy, onClick = tapped {
                busy = true
                scope.launch {
                    problem = controller.shields.addOwnList(text)
                    busy = false
                    if (problem == null) { controller.showMessage("The list is in use"); close() }
                }
            }) { Text(if (busy) "Getting it\u2026" else "Add") }
        },
        dismissButton = { TextButton(onClick = tapped(action = close)) { Text("Cancel", color = c.textSecondary) } },
    )
}

/** Everything you hid on pages, site by site, the one you're on first: each with a switch, and to be taken off the list. */
@Composable
fun HiddenScreen(controller: BrowserController) {
    val c = Cookies.colors
    val s = controller.settings
    val sh = controller.shields
    val here = controller.current?.takeIf { !it.showingHome }?.let { OwnRules.bare(it.pageHost) }.orEmpty()
    val parts = remember(s.ownRules, s.hiddenNames) { sh.hiddenParts() }
    val others = remember(s.ownRules) { OwnRules.others(s.ownRules) }
    var writing by remember { mutableStateOf(false) }
    // The page you came from, as it now has to be.
    val first = remember { sh.hiddenOn(here) }
    DisposableEffect(Unit) { onDispose { if (here.isNotEmpty() && sh.hiddenOn(here) != first) controller.current?.let { controller.retry(it) } } }
    Page("Hidden by you", onBack = { controller.closeScreen() }) {
        if (parts.isEmpty()) Group { RowFrame("Nothing yet", subtitle = "Choose \u22ee \u2192 Hide a part on a page, or hold a picture or a link and choose Hide on this site", icon = Icons.Rounded.Pick) }
        parts.groupBy { it.host }.entries.sortedWith(compareBy({ it.key != here }, { it.key })).forEach { (host, list) ->
            Group(host, inset = 16.dp) {
                list.forEach { p ->
                    RowFrame(
                        p.name.ifEmpty { p.selector }, Modifier.tap(buzz = if (p.on) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = 1f) { sh.setHidden(p, !p.on) },
                        subtitle = if (p.on) "Hidden" else "Shown",
                    ) {
                        RoundIconButton(Icons.Rounded.DeleteOutline, "Take off the list", { sh.dropHidden(p) }, tint = c.textSecondary, size = 40.dp, iconSize = 19.dp)
                        Spacer(Modifier.width(6.dp))
                        GlassSwitch(p.on, { sh.setHidden(p, it) })
                    }
                }
            }
        }
        Group(note = "The file is text that uBlock Origin can read too.") {
            if (s.ownRules.isNotBlank()) RowFrame("Save to a file", Modifier.tap(scaleTo = 1f) { controller.saveOwnRules() }, icon = Icons.Rounded.Upload)
            RowFrame("Add from a file", Modifier.tap(scaleTo = 1f) { controller.addOwnRules() }, icon = Icons.Rounded.Download)
            LinkRow(Icons.Rounded.Edit, "Write rules yourself", others.takeIf { it > 0 }?.toString()) { writing = true }
        }
    }
    if (writing) RulesDialog(controller) { writing = false }
}
