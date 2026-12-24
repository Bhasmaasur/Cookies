package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.data.PasswordStore
import app.cookies.browser.ui.theme.Cookies

/** A labelled text field in the app's style; a password one can be shown with the eye. */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    placeholder: String = "",
    keyboardType: KeyboardType? = null,
) {
    val c = Cookies.colors
    var shown by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Row(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).padding(start = 14.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
                BasicTextField(
                    value, onChange, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                    cursorBrush = SolidColor(c.accentStrong),
                    visualTransformation = if (password && !shown) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType ?: if (password) KeyboardType.Password else KeyboardType.Email,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (password) RoundIconButton(
                if (shown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                if (shown) "Hide password" else "Show password", { shown = !shown }, tint = c.textSecondary, size = 44.dp, iconSize = 20.dp,
            )
        }
    }
}

/** "Save password?" once a sign-in or sign-up went through. The username can be corrected first. */
@Composable
fun SavePasswordSheet(controller: BrowserController, s: Sheet.SavePassword, close: () -> Unit) {
    val c = Cookies.colors
    var user by remember { mutableStateOf(s.username) }
    var pass by remember { mutableStateOf(s.password) }
    val host = PasswordStore.hostOf(s.origin).removePrefix("www.")
    SheetTitle(if (s.update) "Update password?" else "Save password?", "For $host, kept encrypted on this phone")
    Column(Modifier.padding(horizontal = 20.dp)) {
        LabeledField("Username", user, { user = it }, placeholder = "No username")
        LabeledField("Password", pass, { pass = it }, password = true)
        if (!s.origin.startsWith("https://")) {
            Text("This site isn't secure: others on the network could see what's typed into it.", style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!s.update) QuietPill("Never here", { controller.passwords.never(s.origin); close() })
            Spacer(Modifier.weight(1f))
            QuietPill("Not now", close)
            AccentPill(if (s.update) "Update" else "Save", { controller.passwords.save(s.origin, user.trim(), pass); close() }, enabled = pass.isNotEmpty())
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** A site asking for a username and password itself (HTTP authentication). */
@Composable
fun HttpAuthSheet(controller: BrowserController, s: Sheet.HttpAuth, close: () -> Unit) {
    val c = Cookies.colors
    var user by remember { mutableStateOf(s.username) }
    var pass by remember { mutableStateOf(s.password) }
    var keep by remember { mutableStateOf(controller.settings.savePasswords) }
    val answered = remember { booleanArrayOf(false) }
    // Swiped away or replaced: the site gets a "cancelled", so the page doesn't wait forever.
    DisposableEffect(s) { onDispose { if (!answered[0]) runCatching { s.handler.cancel() } } }
    val host = PasswordStore.hostOf(s.origin)
    SheetTitle("Sign in to $host", s.realm.takeIf { it.isNotBlank() }?.let { "“$it”" })
    Column(Modifier.padding(horizontal = 20.dp)) {
        if (s.failed) Text("That username or password didn't work. Try again.", style = MaterialTheme.typography.bodyMedium, color = c.danger, modifier = Modifier.padding(bottom = 6.dp))
        LabeledField("Username", user, { user = it })
        LabeledField("Password", pass, { pass = it }, password = true)
        if (s.origin.startsWith("http://")) {
            Text("This connection isn't secure: others on the network could see this password.", style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(top = 4.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Save to passwords", style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
            Switch(keep, toggled { keep = it }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            QuietPill("Cancel", close)
            AccentPill("Sign in", {
                answered[0] = true
                controller.passwords.answerHttpAuth(s, user.trim(), pass, keep)
                close()
            }, enabled = user.isNotBlank() || pass.isNotEmpty())
        }
        Spacer(Modifier.height(16.dp))
    }
}
