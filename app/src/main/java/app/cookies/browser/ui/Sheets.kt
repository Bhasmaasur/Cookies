package app.cookies.browser.ui

import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.MediaKind
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** The app's bottom sheet: glass or solid like everything else, with its handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSheet(state: androidx.compose.material3.SheetState, dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Cookies.colors
    ModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = state,
        // A tall sheet, or one above the keyboard, stops below the clock instead of sliding under it.
        modifier = Modifier.statusBarsPadding(),
        containerColor = if (LocalGlassOn.current) c.sheet.copy(alpha = if (blurBehindAvailable()) (if (c.isDark) 0.84f else 0.88f) else 0.96f) else c.sheet,
        contentColor = c.text,
        scrimColor = Color.Black.copy(alpha = if (c.isDark) 0.5f else 0.28f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // The handle and the glass rim are drawn inside the sheet itself: a modifier on the sheet
        // is placed before it slides up, so its rim showed as a stray outline at the top of the screen.
        dragHandle = null,
    ) {
        Column(
            (if (LocalGlassOn.current) Modifier.glassRim(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) else Modifier)
                .blurBehind().navigationBarsPadding(),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(c.border),
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(controller: BrowserController) {
    val sheet = controller.sheet ?: return
    if (sheet == Sheet.Menu || sheet == Sheet.Tabs) return // drawn by MenuPopup and TabSwitcher
    key(sheet) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val close: () -> Unit = {
            scope.launch { state.hide() }.invokeOnCompletion { if (controller.sheet == sheet) controller.sheet = null }
        }
        GlassSheet(state, { if (controller.sheet == sheet) controller.sheet = null }) {
            StaggerScope(sheet) { when (sheet) {
                Sheet.Tabs -> {}
                Sheet.Shields -> ShieldsSheet(controller)
                Sheet.Menu -> {}
                Sheet.AddDownload -> AddLinkSheet(controller, close)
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
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, onClick: () -> Unit, tint: Color = Cookies.colors.textSecondary, detail: String? = null) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().appearIn().tap(onClick = onClick, scaleTo = ROW_PRESS).padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------------- tabs

// ------------------------------------------------------------------- shields

@Composable
private fun ShieldsSheet(controller: BrowserController) {
    val c = Cookies.colors
    val tab = controller.current ?: return
    val s = controller.settings
    val host = UrlUtils.displayHost(tab.url)
    val on = s.shieldsOn(tab.pageHost)
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState())) {
        ShieldsHeader(host, on, s.blockAds, tab.blocked, UrlUtils.isHttps(tab.url)) { controller.setShieldsForCurrentSite(it) }
        if (on && s.passAdWalls) SwitchRow(
            "Hide the ad blocker from this site", "For sites that ask you to turn it off. Ads stay blocked but look loaded",
            controller.shields.isQuiet(tab.pageHost), { controller.setQuietForCurrentSite(it) }, Icons.Rounded.VisibilityOff,
        )
        ThisSite(controller, tab)
        SectionLabel("Protection everywhere")
        val changed = { controller.onSettingsChanged() }
        SwitchRow("Block ads & trackers", "EasyList + EasyPrivacy", s.blockAds, { s.blockAds = it; changed() }, Icons.Rounded.Block)
        SwitchRow("Hide ad leftovers", "Clears the empty boxes ads leave behind", s.hideAdLeftovers, { s.hideAdLeftovers = it; changed() }, Icons.Rounded.VisibilityOff, enabled = s.blockAds)
        SwitchRow("Upgrade to HTTPS", "Uses encrypted connections whenever a site has one", s.httpsUpgrade, { s.httpsUpgrade = it; changed() }, Icons.Rounded.Https)
        SwitchRow("Block third-party cookies", "Stops cross-site tracking cookies", s.blockThirdPartyCookies, { s.blockThirdPartyCookies = it; changed() }, Icons.Rounded.Cookie)
        SwitchRow("Fingerprint guard", "Blurs canvas, audio and hardware details", s.fingerprintGuard, { s.fingerprintGuard = it; changed() }, Icons.Rounded.Fingerprint, enabled = s.blockAds)
        SwitchRow("Block pop-ups", "Only windows you tap to open are allowed", s.blockPopups, { s.blockPopups = it }, Icons.Rounded.WebAsset)
        FilterListsRow(controller)
        Spacer(Modifier.height(8.dp))
    }
}


/** Whose site this is, as far as that's certain, its certificate, and the extra protection. */
@Composable
private fun ThisSite(controller: BrowserController, tab: app.cookies.browser.browser.BrowserTab) {
    val c = Cookies.colors
    val s = controller.settings
    val host = tab.pageHost
    if (host.isEmpty()) return
    SectionLabel("This site")
    val certain = remember(host) { app.cookies.browser.security.SafeSites.certainly(host) }
    val secure = UrlUtils.isHttps(tab.url) && tab.error == null
    if (certain != null && secure) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.VerifiedUser, null, tint = c.accentStrong, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(certain, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
    }
    val cert = remember(tab.url, secure) { if (secure) runCatching { tab.webView?.certificate }.getOrNull() else null }
    if (cert != null) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Https, null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(cert.issuedTo?.oName?.takeIf { it.isNotBlank() }?.let { "Certificate of $it" } ?: "Certificate for ${cert.issuedTo?.cName.orEmpty().ifBlank { host }}",
                style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text(
                listOfNotNull(cert.issuedBy?.oName?.takeIf { it.isNotBlank() }?.let { "Checked by $it" },
                    cert.validNotAfterDate?.let { "valid until " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(it) }).joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
        }
    }
    SwitchRow(
        "Extra protection",
        if (controller.safety.sites.isCertain(host)) "Always on for this site: encrypted only, no screenshots, nothing of it kept, no scripts of Cookies\u2019 own"
        else "For banking and other important sites: encrypted only, no screenshots, nothing of it kept, no scripts of Cookies\u2019 own",
        controller.safety.isProtected(host), { controller.setProtectionForCurrentSite(it) }, Icons.Rounded.Security, enabled = !controller.safety.sites.isCertain(host),
    )
}

@Composable
fun ShieldsHeader(host: String, on: Boolean, enabled: Boolean, blocked: Int, secure: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(if (on) c.accentSoft else c.surface), contentAlignment = Alignment.Center) {
            Icon(if (on) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator, null, tint = if (on) c.accentStrong else c.textTertiary, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(host, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (!enabled) "Shields are off everywhere" else if (on) "Shields are up" else "Shields are down for this site",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
        }
        androidx.compose.material3.Switch(
            checked = on, enabled = enabled, onCheckedChange = toggled(onToggle),
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accentStrong,
                uncheckedThumbColor = c.textTertiary, uncheckedTrackColor = c.surface, uncheckedBorderColor = c.border,
            ),
        )
    }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().glassSurface(RoundedCornerShape(20.dp), c.surface).padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(blocked, transitionSpec = {
                (slideInVertically { -it / 2 } + fadeIn(tween(150))) togetherWith (slideOutVertically { it / 2 } + fadeOut(tween(120)))
            }, label = "blocked") { n ->
                Text(formatCount(n.toLong()), style = MaterialTheme.typography.headlineMedium, color = c.text)
            }
            Text("blocked on this page", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(if (secure) Icons.Rounded.Lock else Icons.Rounded.Https, null, tint = if (secure) c.accentStrong else c.danger, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp).size(26.dp))
            Text(if (secure) "encrypted connection" else "not encrypted", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
        }
    }
}

@Composable
fun FilterListsRow(controller: BrowserController) {
    val c = Cookies.colors
    val sh = controller.shields
    val scope = controller.app.appScope
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Filter lists", style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text(
                if (sh.ready) "${formatCount(sh.ruleCount.toLong())} rules · updated ${formatAgo(controller.settings.filtersUpdatedAt)}" else "Loading rules…",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
        }
        if (sh.updating) {
            CircularProgressIndicator(color = c.accentStrong, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            QuietPill("Update", {
                scope.launch {
                    val ok = sh.update() and sh.updateThreats()
                    controller.showMessage(if (ok) "Filter lists are up to date" else "Couldn't update the lists right now")
                    if (ok) controller.onSettingsChanged()
                }
            }, icon = Icons.Rounded.Refresh)
        }
    }
}

// ---------------------------------------------------------------------- menu

// ---------------------------------------------------------------------- link

@Composable
private fun LinkSheet(controller: BrowserController, s: Sheet.Link, close: () -> Unit) {
    val c = Cookies.colors
    val link = s.linkUrl?.takeIf { it.startsWith("http") }
    val image = s.imageUrl?.takeIf { it.startsWith("http") || it.startsWith("data:") }
    val referer = controller.tabs.firstOrNull { it.id == s.tabId }?.url
    SheetTitle(
        if (link != null) UrlUtils.displayHost(link).ifEmpty { "Link" } else "Image",
        link ?: image?.take(200),
    )
    if (link != null) {
        ActionRow(Icons.Rounded.Tab, "Open in new tab", { controller.openInNewTab(link, select = true); close() })
        ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Open in background", { controller.openInNewTab(link, select = false); close() })
        ActionRow(Icons.Rounded.Download, "Download link", {
            controller.requestDownload(Sheet.DownloadPrompt(link, android.webkit.URLUtil.guessFileName(link, null, null), -1, null, referer, null, app.cookies.browser.media.MediaDetector.classify(link) == app.cookies.browser.media.MediaKind.STREAM))
        }, tint = c.accentStrong, detail = "Fast, with ${controller.settings.connectionsPerDownload} connections")
        ActionRow(Icons.Rounded.StarBorder, "Bookmark link", {
            controller.bookmarks.add(link, UrlUtils.displayHost(link)); controller.showMessage("Bookmarked"); close()
        })
        ActionRow(Icons.Rounded.ContentCopy, "Copy link", { controller.copy(link); close() })
        val cleanLink = androidx.compose.runtime.remember(link) { app.cookies.browser.browser.CleanLinks.alternative(link) }
        if (cleanLink != null) ActionRow(Icons.Rounded.ContentCopy, "Copy clean link", { controller.copy(cleanLink); close() })
        ActionRow(Icons.Rounded.Share, "Share link", { controller.share(link); close() })
    }
    if (image != null) {
        ActionRow(Icons.Rounded.Image, "Download image", {
            if (image.startsWith("data:")) { close(); controller.showMessage("Long-press the image after it loads fully") }
            else controller.requestDownload(Sheet.DownloadPrompt(image, android.webkit.URLUtil.guessFileName(image, null, null), -1, null, referer, null, false))
        }, tint = c.accentStrong)
        if (image.startsWith("http")) {
            ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Open image in new tab", { controller.openInNewTab(image, select = true); close() })
            ActionRow(Icons.Rounded.Link, "Copy image address", { controller.copy(image); close() })
        }
    }
    Spacer(Modifier.height(8.dp))
}

// ------------------------------------------------------------------ download

@Composable
fun FieldBox(value: String, onChange: (String) -> Unit, placeholder: String, keyboardType: KeyboardType = KeyboardType.Text, minHeight: Dp = 50.dp) {
    val c = Cookies.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .then(
                if (LocalGlassOn.current) Modifier.glassSurface(RoundedCornerShape(16.dp), c.raised)
                else Modifier.clip(RoundedCornerShape(16.dp)).background(c.raised).border(1.dp, c.border, RoundedCornerShape(16.dp)),
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            FileTypeIcon(name, p.mime, 48.dp)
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
        if (p.isApp) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.danger.copy(alpha = 0.12f)).padding(14.dp)) {
                Icon(Icons.Rounded.GppMaybe, null, tint = c.danger, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    "This is an app. Fake banking, delivery and support apps come from websites and can read your messages and codes. " +
                        "Banks only offer theirs in the Play Store. Download it only if you trust ${from.ifEmpty { "this site" }}.",
                    style = MaterialTheme.typography.bodySmall, color = c.text,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("File name", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        FieldBox(name, { name = it }, "File name")
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Cancel", style = MaterialTheme.typography.labelLarge, color = c.textSecondary,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).tap { close() }.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Spacer(Modifier.width(6.dp))
            AccentPill("Download", {
                controller.startDownload(p.url, name.ifBlank { p.fileName }, p.isStream, p.referer, p.userAgent, p.mime, nameLocked = name != p.fileName,
                    postBody = p.postBody, fallbackUrl = p.fallbackUrl, singleRequest = p.singleRequest, pageTabId = p.pageTabId)
            }, icon = Icons.Rounded.Download)
        }
        Spacer(Modifier.height(12.dp))
    }
}
