package app.cookies.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.data.SavedLogin
import app.cookies.browser.ui.theme.Cookies

/**
 * The password manager: every saved sign-in, searchable, to view, copy, change or delete; the
 * settings for saving and filling; import from Chrome, Brave, Firefox, Bitwarden and others; export.
 * It opens only after the screen lock, and closes when you leave the app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PasswordsScreen(controller: BrowserController) {
    val c = Cookies.colors
    val store = controller.passwords.store
    val s = controller.settings
    val version = store.version
    var query by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val logins = remember(version, query) {
        val q = query.trim().lowercase()
        store.logins.filter { q.isEmpty() || it.host.contains(q) || it.username.lowercase().contains(q) }
            .sortedWith(compareBy({ it.host.removePrefix("www.") }, { it.username }))
    }
    val never = remember(version) { store.neverSave.sorted() }

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("Passwords", onBack = { controller.closeScreen() }) {
            RoundIconButton(Icons.Rounded.Download, "Import passwords", { dialog = "import" }, tint = c.textSecondary)
            if (store.count > 0) RoundIconButton(Icons.Rounded.Upload, "Export passwords", { dialog = "export" }, tint = c.textSecondary)
        }
        if (store.unreadable) {
            Column(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).padding(16.dp)) {
                Text("Your saved passwords can't be opened", style = MaterialTheme.typography.titleMedium, color = c.danger)
                Text(
                    "Their key is kept by your phone's security hardware, and it can't be used any more (this happens after some phone resets). " +
                        "Starting over keeps the old file aside and lets you save passwords again.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(vertical = 8.dp),
                )
                AccentPill("Start over", { store.startOver() })
            }
        }
        SearchField(query, { query = it }, "Search passwords")
        LazyColumn(Modifier.weight(1f).elastic(), contentPadding = PaddingValues(bottom = 40.dp)) {
            item(key = "settings") {
                Column(Modifier.padding(top = 4.dp)) {
                    SwitchRow("Offer to save passwords", "After you sign in or sign up on a site", s.savePasswords,
                        { s.savePasswords = it; controller.onSettingsChanged() }, Icons.Rounded.Key)
                    SwitchRow("Fill in saved passwords", "Shown above the keyboard in sign-in forms", s.fillPasswords,
                        { s.fillPasswords = it; controller.onSettingsChanged() }, Icons.Rounded.Password)
                    SwitchRow("Screen lock before filling", "Ask for your fingerprint, face or screen lock each time", s.authBeforeFill,
                        { s.authBeforeFill = it }, Icons.Rounded.Fingerprint, enabled = s.fillPasswords)
                }
            }
            item(key = "head") {
                SectionLabel(if (store.count == 0) "No saved passwords" else "${store.count} saved")
            }
            if (store.count == 0) item(key = "empty") {
                Text(
                    "When you sign in or sign up on a site, Cookies offers to save the password here, encrypted with a key " +
                        "only this phone holds. To bring passwords from another browser, export them there as a CSV file " +
                        "and tap the import button above.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            items(logins, key = { it.id }) { l ->
                Row(
                    Modifier.fillMaxWidth().animateItem().tap(scaleTo = ROW_PRESS) { openId = l.id }.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiteIcon(l.host.removePrefix("www."), null, 36.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.host.removePrefix("www."), style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(l.username.ifEmpty { "No username" }, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (never.isNotEmpty()) {
                item(key = "never-head") { SectionLabel("Never saved on") }
                items(never, key = { "n-$it" }) { o ->
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(o.substringAfter("://").removePrefix("www."), style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                        RoundIconButton(Icons.Rounded.Close, "Allow saving again", { store.removeNever(o) }, tint = c.textTertiary, size = 40.dp, iconSize = 18.dp)
                    }
                }
            }
        }
    }

    openId?.let { id ->
        val login = store.logins.firstOrNull { it.id == id }
        if (login == null) openId = null else LoginDialog(controller, login) { openId = null }
    }
    when (dialog) {
        "import" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = glassPopupColor(c.raised), modifier = Modifier.glassDialog(),
            title = { Text("Import passwords", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Pick a CSV file exported from Chrome, Brave, Edge, Firefox, Bitwarden, 1Password or another password manager. " +
                        "Passwords already saved for the same site and username are updated. Delete the file afterwards: it isn't encrypted.",
                    color = c.textSecondary,
                )
            },
            confirmButton = { TextButton(onClick = tapped { dialog = null; controller.importPasswords() }) { Text("Choose file", color = c.accentStrong) } },
            dismissButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel", color = c.textSecondary) } },
        )
        "export" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = glassPopupColor(c.raised), modifier = Modifier.glassDialog(),
            title = { Text("Export passwords?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This writes all ${store.count} passwords, unencrypted, to a file you choose, so another browser or password manager " +
                        "can import them. Anyone who gets the file can read them: delete it once you're done.",
                    color = c.textSecondary,
                )
            },
            confirmButton = { TextButton(onClick = tapped { dialog = null; controller.exportPasswords() }) { Text("Export", color = c.danger) } },
            dismissButton = { TextButton(onClick = tapped { dialog = null }) { Text("Cancel", color = c.textSecondary) } },
        )
    }
}

/** One saved sign-in: the password hidden until the eye is tapped, copy buttons, change and delete. */
@Composable
private fun LoginDialog(controller: BrowserController, login: SavedLogin, close: () -> Unit) {
    val c = Cookies.colors
    val store = controller.passwords.store
    var editing by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf(login.username) }
    var pass by remember { mutableStateOf(login.password) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = close,
        containerColor = glassPopupColor(c.raised), modifier = Modifier.glassDialog(),
        title = { Text(login.host.removePrefix("www."), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(login.origin, style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(bottom = 8.dp))
                if (editing) {
                    LabeledField("Username", user, { user = it })
                    LabeledField("Password", pass, { pass = it }, password = true)
                    error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.danger) }
                } else {
                    DetailRow("Username", login.username.ifEmpty { "No username" }) {
                        if (login.username.isNotEmpty()) RoundIconButton(Icons.Rounded.ContentCopy, "Copy username", { controller.copySecret(login.username, "Username") }, tint = c.textSecondary, size = 40.dp, iconSize = 18.dp)
                    }
                    DetailRow("Password", if (shown) login.password else "•".repeat(minOf(login.password.length, 14)), mono = shown) {
                        RoundIconButton(if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (shown) "Hide password" else "Show password", { shown = !shown }, tint = c.textSecondary, size = 40.dp, iconSize = 18.dp)
                        RoundIconButton(Icons.Rounded.ContentCopy, "Copy password", { controller.copySecret(login.password) }, tint = c.textSecondary, size = 40.dp, iconSize = 18.dp)
                    }
                    if (login.timesUsed > 0) Text("Filled ${login.timesUsed} time${if (login.timesUsed == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
        confirmButton = {
            if (editing) TextButton(onClick = tapped {
                if (store.edit(login.id, user.trim(), pass)) { editing = false; error = null }
                else error = if (pass.isEmpty()) "The password can't be empty" else "That username is already saved for this site"
            }) { Text("Save", color = c.accentStrong) }
            else TextButton(onClick = tapped(action = close)) { Text("Done", color = c.accentStrong) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!editing) {
                    TextButton(onClick = tapped { confirmDelete = true }) { Text("Delete", color = c.danger) }
                    TextButton(onClick = tapped { editing = true }) { Text("Edit", color = c.textSecondary) }
                } else TextButton(onClick = tapped { editing = false; user = login.username; pass = login.password; error = null }) { Text("Cancel", color = c.textSecondary) }
            }
        },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = glassPopupColor(c.raised), modifier = Modifier.glassDialog(),
        title = { Text("Delete this password?", style = MaterialTheme.typography.headlineSmall) },
        text = { Text("Your account on ${login.host.removePrefix("www.")} isn't affected, but Cookies won't remember the password any more.", color = c.textSecondary) },
        confirmButton = { TextButton(onClick = tapped { store.delete(login.id); confirmDelete = false; close() }) { Text("Delete", color = c.danger) } },
        dismissButton = { TextButton(onClick = tapped { confirmDelete = false }) { Text("Cancel", color = c.textSecondary) } },
    )
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false, actions: @Composable () -> Unit) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            Text(
                value, style = MaterialTheme.typography.bodyLarge.let { if (mono) it.copy(fontFamily = FontFamily.Monospace) else it },
                color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
    Box(Modifier.height(1.dp))
}

