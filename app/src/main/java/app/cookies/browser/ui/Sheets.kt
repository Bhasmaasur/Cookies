package app.cookies.browser.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import app.cookies.browser.downloads.Start
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.media.MediaKind
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image

private val SheetShape = RoundedCornerShape(38.dp)

/** The app's bottom sheet: a pane of glass that floats just off the edges of the screen, with its handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSheet(state: androidx.compose.material3.SheetState, dismiss: () -> Unit, ownBack: Boolean = false, leaving: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val c = Cookies.colors
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = state,
        // A sheet with pages of its own goes back through those first, with a BackHandler inside it.
        properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = !ownBack),
        // A tall sheet, or one above the keyboard, stops below the clock instead of sliding under it.
        modifier = Modifier.statusBarsPadding(),
        // The pane is drawn inside: Material's own surface would reach the edges of the screen.
        containerColor = Color.Transparent, contentColor = c.text, tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (c.isDark) 0.42f else 0.20f),
        shape = androidx.compose.ui.graphics.RectangleShape,
        dragHandle = null,
    ) {
        // What's behind goes out of focus as the sheet comes up, and is by the time it's half way: its glass is easy to read then.
        var tall by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val screen = androidx.compose.ui.platform.LocalView.current
        val up = { if (tall == 0) 0f else runCatching { (screen.rootView.height - state.requireOffset()) / tall * 2f }.getOrDefault(0f) }
        Column(
            Modifier.blurBehind(there = up).onSizeChanged { tall = it.height }.navigationBarsPadding().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                // On its way out nothing in it answers any more: a second tap would do the same thing again.
                .pointerInput(leaving) { if (leaving) awaitPointerEventScope { while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() } } }
                .clip(SheetShape).background(glassPopupColor(c.sheet)).glassEdge(SheetShape),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = 8.dp)
                    .size(width = 38.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(c.text.copy(alpha = 0.22f)),
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(controller: BrowserController) {
    // (The others are drawn by MenuPopup, QuickMenu and TabSwitcher.)
    val wanted = controller.sheet?.takeUnless { it == Sheet.Menu || it is Sheet.Quick || it == Sheet.Tabs }
    // Something done in a sheet, a download begun or a page opened, takes it away. It slides down then too: it used to be gone
    // from one picture to the next, and the blur behind it with it.
    var shown by remember { mutableStateOf<Sheet?>(null) }
    if (wanted != null) shown = wanted
    val sheet = shown ?: return
    val leaving = wanted == null
    key(sheet) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val left = remember { booleanArrayOf(false) }
        androidx.compose.runtime.LaunchedEffect(leaving) {
            if (leaving) {
                left[0] = true
                // However its way out ends (a tap beside it takes over from here), it's gone afterwards, unless it's wanted again.
                try { state.hide() } finally { if (controller.sheet.let { it == null || it == Sheet.Menu || it is Sheet.Quick || it == Sheet.Tabs }) shown = null }
            }
            // Asked for again on its way out: back up.
            else if (left[0]) { left[0] = false; state.show() }
        }
        val close: () -> Unit = {
            scope.launch { state.hide() }.invokeOnCompletion { if (controller.sheet == sheet) controller.sheet = null }
        }
        GlassSheet(state, { if (controller.sheet == sheet) controller.sheet = null }, ownBack = sheet == Sheet.AddDownload, leaving = leaving) {
            StaggerScope(sheet) { when (sheet) {
                Sheet.Tabs -> {}
                Sheet.Shields -> ShieldsSheet(controller)
                Sheet.Menu, is Sheet.Quick -> {}
                Sheet.AddDownload -> AddLinkSheet(controller, close)
                Sheet.Translate -> TranslateSheet(controller, close)
                Sheet.ClosedTabs -> ClosedTabsSheet(controller)
                is Sheet.Link -> LinkSheet(controller, sheet, close)
                is Sheet.DownloadPrompt -> DownloadPromptSheet(controller, sheet, close)
                is Sheet.SavePassword -> SavePasswordSheet(controller, sheet, close)
                Sheet.Accounts -> AccountsSheet(controller)
                is Sheet.AddAccount -> AddAccountSheet(controller, sheet.provider)
                is Sheet.Account -> AccountSheet(controller, sheet.id)
                is Sheet.HttpAuth -> HttpAuthSheet(controller, sheet, close)
            } }
        }
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, onClick: () -> Unit, tint: Color = Cookies.colors.textSecondary, detail: String? = null) {
    RowFrame(text, Modifier.appearIn().tap(onClick = onClick, scaleTo = 1f), subtitle = detail, icon = icon, titleColor = if (tint == Cookies.colors.danger) tint else Cookies.colors.text)
}

// ---------------------------------------------------------------------- tabs

// ------------------------------------------------------------------- shields

@Composable
private fun ShieldsSheet(controller: BrowserController) {
    val c = Cookies.colors
    val tab = controller.current ?: return
    val s = controller.settings
    val host = UrlUtils.displayHost(tab.shownUrl)
    val on = s.shieldsOn(tab.pageHost)
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState())) {
        ShieldsHeader(host, on, s.blockAds, tab.blocked, tab.arrived && UrlUtils.isHttps(tab.shownUrl)) { controller.setShieldsForCurrentSite(it) }
        if (on && s.passAdWalls) Group { SwitchRow(
            "Hide the ad blocker from this site", "For sites that ask you to turn it off. Ads stay blocked but look loaded",
            controller.shields.isQuiet(tab.pageHost), { controller.setQuietForCurrentSite(it) }, Icons.Rounded.VisibilityOff,
        ) }
        if (on && tab.pageHost.isNotEmpty()) {
            var showing by remember { mutableStateOf<String?>(null) }
            val names = remember(tab.blocked) { tab.blockedFrom.entries.sortedByDescending { it.value }.map { it.key to it.value } }
            val hidden = remember(s.ownRules, tab.pageHost) { controller.shields.hiddenOn(tab.pageHost).size }
            Group {
                if (names.isNotEmpty()) LinkRow(Icons.Rounded.Block, "Who was blocked", "${names.size}") { showing = "blocked" }
                if (!controller.safety.isProtected(tab.pageHost)) RowFrame("Hide something on this page", Modifier.tap(scaleTo = 1f) { controller.sheet = null; controller.tools.startPicking() }, icon = Icons.Rounded.Pick)
                if (hidden > 0) LinkRow(Icons.Rounded.VisibilityOff, "Hidden by you here", "$hidden") { controller.sheet = null; controller.open(app.cookies.browser.Screen.HIDDEN) }
            }
            when (showing) {
                "blocked" -> BlockedDialog(names) { showing = null }
            }
        }
        ThisSite(controller, tab)
        val changed = { controller.onSettingsChanged() }
        Group("Protection everywhere") {
        SwitchRow("Block ads & trackers", "EasyList + EasyPrivacy", s.blockAds, { s.blockAds = it; changed() }, Icons.Rounded.Block)
        SwitchRow("Hide ad leftovers", "Clears the empty boxes ads leave behind", s.hideAdLeftovers, { s.hideAdLeftovers = it; changed() }, Icons.Rounded.VisibilityOff, enabled = s.blockAds)
        SwitchRow("Upgrade to HTTPS", "Uses encrypted connections whenever a site has one", s.httpsUpgrade, { s.httpsUpgrade = it; changed() }, Icons.Rounded.Https)
        SwitchRow("Block third-party cookies", "Stops cross-site tracking cookies", s.blockThirdPartyCookies, { s.blockThirdPartyCookies = it; changed() }, Icons.Rounded.Cookie)
        SwitchRow("Fingerprint guard", "Blurs canvas, audio and hardware details", s.fingerprintGuard, { s.fingerprintGuard = it; changed() }, Icons.Rounded.Fingerprint, enabled = s.blockAds)
        SwitchRow("Block pop-ups", "Only windows you tap to open are allowed", s.blockPopups, { s.blockPopups = it }, Icons.Rounded.WebAsset)
        LinkRow(Icons.Rounded.Filter, "All of Shields", null) { controller.open(app.cookies.browser.Screen.SHIELD_SETTINGS) }
        FilterListsRow(controller)
        }
    }
}


/** The companies whose requests were stopped on this page, the most insistent first. */
@Composable
private fun BlockedDialog(names: List<Pair<String, Int>>, close: () -> Unit) {
    val c = Cookies.colors
    AlertDialog(
        onDismissRequest = close, title = { Text("Who was blocked") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                names.take(80).forEach { (name, n) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("$n", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = tapped(action = close)) { Text("Done") } },
    )
}

/** The tabs closed since Cookies started, the last one first. */
@Composable
private fun ClosedTabsSheet(controller: BrowserController) {
    val c = Cookies.colors
    val pages = remember { controller.closedPages.toList() }
    SheetTitle("Closed tabs", if (pages.isEmpty()) null else "Kept until you close Cookies")
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState())) {
        if (pages.isEmpty()) Text("Tabs you close show up here.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 26.dp))
        else Group(inset = 16.dp) { pages.forEach { p -> RowFrame(p.title.take(120), Modifier.tap(scaleTo = 1f) { controller.reopenClosed(p) }, subtitle = UrlUtils.displayHost(p.url) + " \u00b7 " + formatAgo(p.at)) } }
    }
}

/** Whose site this is, as far as that's certain, its certificate, and the extra protection. */
@Composable
private fun ThisSite(controller: BrowserController, tab: app.cookies.browser.browser.BrowserTab) {
    val c = Cookies.colors
    val s = controller.settings
    val host = tab.pageHost
    if (host.isEmpty()) return
    val certain = remember(host) { app.cookies.browser.security.SafeSites.certainly(host) }
    val secure = tab.arrived && UrlUtils.isHttps(tab.shownUrl)
    val cert = remember(tab.shownUrl, secure) { if (secure) runCatching { tab.webView?.certificate }.getOrNull() else null }
    Group("This site") {
        if (certain != null && secure) RowFrame(certain, icon = Icons.Rounded.VerifiedUser)
        if (cert != null) RowFrame(
            cert.issuedTo?.oName?.takeIf { it.isNotBlank() }?.let { "Certificate of $it" } ?: "Certificate for ${cert.issuedTo?.cName.orEmpty().ifBlank { host }}",
            subtitle = listOfNotNull(cert.issuedBy?.oName?.takeIf { it.isNotBlank() }?.let { "Checked by $it" },
                cert.validNotAfterDate?.let { "valid until " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(it) }).joinToString(", "),
            icon = Icons.Rounded.Https,
        )
        SwitchRow(
            "Extra protection",
            if (controller.safety.sites.isCertain(host)) "Always on for this site: encrypted only, no screenshots, nothing of it kept, no scripts of Cookies\u2019 own"
            else "For banking and other important sites: encrypted only, no screenshots, nothing of it kept, no scripts of Cookies\u2019 own",
            controller.safety.isProtected(host), { controller.setProtectionForCurrentSite(it) }, Icons.Rounded.Security, enabled = !controller.safety.sites.isCertain(host),
        )
        if (!tab.isPrivate) {
            val site = remember(host) { UrlUtils.site(host) }
            SwitchRow("Forget when closed", "Its cookies and everything it stored go with its last tab", s.forgetsOnClose(site), { s.setForgetsOnClose(site, it) }, Icons.Rounded.AutoDelete)
        }
        SwitchRow("Block scripts", "The strictest choice. Most sites need scripts to work", s.scriptsBlocked(host), { controller.setScriptsForCurrentSite(it) }, Icons.Rounded.Block)
    }
}

@Composable
fun ShieldsHeader(host: String, on: Boolean, enabled: Boolean, blocked: Int, secure: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(52.dp).then(if (on) Modifier.filled(CircleShape, c.mark) else Modifier.clip(CircleShape).background(c.fill)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (on) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator, null, tint = if (on) c.onMark else c.textTertiary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(host, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (!enabled) "Shields are off everywhere" else if (on) "Shields are up" else "Shields are down for this site",
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
            )
        }
        GlassSwitch(on, toggled(onToggle), enabled = enabled)
    }
    Row(
        Modifier.padding(start = PageMargin, end = PageMargin, bottom = 20.dp).fillMaxWidth().clip(CardShape).background(c.surface).padding(vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(blocked, transitionSpec = {
                (slideInVertically { -it / 2 } + fadeIn(tween(150))) togetherWith (slideOutVertically { it / 2 } + fadeOut(tween(120)))
            }, label = "blocked") { n ->
                Text(formatCount(n.toLong()), style = MaterialTheme.typography.headlineMedium, color = c.text)
            }
            Text("blocked on this page", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(if (secure) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = if (secure) Color(0xFF2DB457) else c.danger, modifier = Modifier.padding(top = 4.dp, bottom = 5.dp).size(24.dp))
            Text(if (secure) "encrypted connection" else "not encrypted", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
    }
}

@Composable
fun FilterListsRow(controller: BrowserController, modifier: Modifier = Modifier, tile: Dp = 30.dp) {
    val c = Cookies.colors
    val sh = controller.shields
    val scope = controller.app.appScope
    RowFrame(
        "Filter lists", modifier, icon = Icons.Rounded.Layers, tile = tile,
        subtitle = if (sh.ready) "${formatCount(sh.ruleCount.toLong())} rules \u00b7 updated ${formatAgo(controller.settings.filtersUpdatedAt)}" else "Loading rules\u2026",
    ) {
        if (sh.updating) CircularProgressIndicator(color = c.accentStrong, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        else QuietPill("Update", {
            scope.launch {
                val ok = sh.update() and sh.updateThreats()
                controller.showMessage(if (ok) "Filter lists are up to date" else "Couldn't update the lists right now")
                if (ok) controller.onSettingsChanged()
            }
        })
    }
}

// ---------------------------------------------------------------------- menu

// ---------------------------------------------------------------------- link

@Composable
private fun LinkSheet(controller: BrowserController, s: Sheet.Link, close: () -> Unit) {
    val c = Cookies.colors
    val link = s.linkUrl?.takeIf { it.startsWith("http") }
    val image = s.imageUrl?.takeIf { it.startsWith("http") || it.startsWith("data:") }
    val from = (controller.tabs + controller.windows).firstOrNull { it.id == s.tabId }
    val referer = from?.url
    SheetTitle(
        if (link != null) UrlUtils.displayHost(link).ifEmpty { "Link" } else "Image",
        link ?: image?.take(200),
    )
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState())) {
    if (link != null) Group {
        ActionRow(Icons.Rounded.Tab, "Open in new tab", { controller.openInNewTab(link, select = true); close() })
        ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Open in background", { controller.openInNewTab(link, select = false); close() })
        ActionRow(Icons.Rounded.Download, "Download link", {
            controller.requestDownload(Sheet.DownloadPrompt(link, android.webkit.URLUtil.guessFileName(link, null, null), -1, null, referer, null, app.cookies.browser.media.MediaDetector.classify(link) == app.cookies.browser.media.MediaKind.STREAM, session = controller.sessionOf(from)))
        }, tint = c.accentStrong, detail = "Fast, with ${controller.settings.connectionsPerDownload} connections")
        ActionRow(Icons.Rounded.StarBorder, "Bookmark link", {
            controller.bookmarks.add(link, UrlUtils.displayHost(link)); controller.showMessage("Bookmarked"); close()
        })
        ActionRow(Icons.Rounded.ContentCopy, "Copy link", { controller.copy(link); close() })
        val cleanLink = androidx.compose.runtime.remember(link) { app.cookies.browser.browser.CleanLinks.alternative(link) }
        if (cleanLink != null) ActionRow(Icons.Rounded.ContentCopy, "Copy clean link", { controller.copy(cleanLink); close() })
        ActionRow(Icons.Rounded.Share, "Share link", { controller.share(link); close() })
    }
    if (image != null) Group {
        ActionRow(Icons.Rounded.Image, "Download image", { controller.downloadImage(image, referer, controller.sessionOf(from)) }, tint = c.accentStrong)
        if (image.startsWith("http")) {
            ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Open image in new tab", { controller.openInNewTab(image, select = true); close() })
            ActionRow(Icons.Rounded.Link, "Copy image address", { controller.copy(image); close() })
        }
    }
    val tab = controller.current
    if (tab != null && tab.id == s.tabId && controller.tools.canPick(tab)) Group {
        ActionRow(Icons.Rounded.Pick, "Hide on this site", { close(); controller.tools.startPicking(atFinger = true) }, detail = "See it framed first, then hide it")
    }
    }
}

// ------------------------------------------------------------------ download

/** A text field on its own ground; [PlainField] where something else is the ground. */
@Composable
fun FieldBox(value: String, onChange: (String) -> Unit, placeholder: String, keyboardType: KeyboardType = KeyboardType.Text, minHeight: Dp = 52.dp) =
    Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Cookies.colors.surface)) { PlainField(value, onChange, placeholder, keyboardType, minHeight) }

@Composable
fun PlainField(value: String, onChange: (String) -> Unit, placeholder: String, keyboardType: KeyboardType = KeyboardType.Text, minHeight: Dp = 48.dp) {
    val c = Cookies.colors
    Box(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
        BasicTextField(
            value = value, onValueChange = onChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
            cursorBrush = SolidColor(c.accentStrong),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done, autoCorrectEnabled = false),
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DownloadPromptSheet(controller: BrowserController, p: Sheet.DownloadPrompt, close: () -> Unit) {
    val c = Cookies.colors
    var name by remember { mutableStateOf(p.fileName) }
    // A file the page made itself (data:, blob:) comes from that page.
    val from = UrlUtils.displayHost(p.url).ifEmpty { p.referer?.let(UrlUtils::displayHost).orEmpty() }
    SheetTitle("Download file?")
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FileTypeIcon(name, p.mime, 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(if (p.size > 0) formatBytes(p.size) else null, from.ifEmpty { null }).joinToString(" · ").ifEmpty { "Size unknown" },
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, null, tint = c.accentStrong, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (p.isStream) "Saves the whole stream as one video" else if (p.singleRequest || p.url.startsWith("data:")) "Saves the original file" else "Resumes when the server supports it",
                        style = MaterialTheme.typography.bodySmall, color = c.accentStrong,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("File name", style = MaterialTheme.typography.titleSmall, color = c.textSecondary, modifier = Modifier.padding(start = 14.dp, bottom = 7.dp))
        FieldBox(name, { name = it }, "File name")
        Spacer(Modifier.height(14.dp))
        // What a page made itself is only there now.
        val canWait = p.url.startsWith("http")
        val times = remember { listOf("Now" to Start.NOW, "On Wi-Fi" to Start(onWifi = true), "In an hour" to Start(System.currentTimeMillis() + 3_600_000L)) + listOf(1, 7).map { h -> Start.nextAt(h).let { clockTime(it.at) to it } } }
        var time by remember { mutableIntStateOf(0) }
        if (canWait) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            times.forEachIndexed { i, (label, _) ->
                Text(
                    label, style = MaterialTheme.typography.titleSmall, color = if (i == time) c.onMark else c.text,
                    modifier = Modifier.clip(CircleShape).background(if (i == time) c.mark else c.fill).tap(buzz = Buzz.TICK) { time = i }.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
        if (p.session != null && p.url.startsWith("http")) Text(
            "From a private tab: it doesn\u2019t use your sign-ins, and it\u2019s forgotten if Cookies is closed before it\u2019s done.",
            style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp),
        )
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(52.dp).clip(CircleShape).background(c.fill).tap { close() }, contentAlignment = Alignment.Center,
            ) { Text("Cancel", style = MaterialTheme.typography.titleMedium, color = c.text) }
            MainButton(if (time == 0) "Download" else "Download later", {
                controller.startDownload(p.url, name.ifBlank { p.fileName }, p.isStream, p.referer, p.userAgent, p.mime, nameLocked = name != p.fileName,
                    postBody = p.postBody, fallbackUrl = p.fallbackUrl, singleRequest = p.singleRequest, pageTabId = p.pageTabId, start = times[time].second, session = p.session)
            }, Modifier.weight(1.4f), icon = Icons.Rounded.Download)
        }
        Spacer(Modifier.height(12.dp))
    }
}
