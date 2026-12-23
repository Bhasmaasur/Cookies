package app.cookies.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.ui.theme.Cookies

/**
 * Saved passwords above the keyboard, as in Chrome: tap one to fill the sign-in form; in a sign-up
 * form, "Suggest strong password" fills a new one. The key opens the password manager.
 */
/** The bar's height (its hairline included): the page shrinks by this while it shows, so nothing is under it. */
val PasswordBarHeight = 53.dp

/** Whether the saved-passwords bar is showing above the keyboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun passwordBarShowing(controller: BrowserController): Boolean {
    val offer = controller.passwords.offer
    return offer != null && WindowInsets.isImeVisible && offer.tabId == controller.front?.id &&
        controller.sheet == null && !controller.editingAddress && !controller.findOpen && (controller.screens.isEmpty() || controller.window != null)
}

@Composable
fun PasswordBar(controller: BrowserController) {
    val offer = controller.passwords.offer
    val show = passwordBarShowing(controller)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = show,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(120)) + slideInVertically(tween(160)) { it / 2 },
            exit = fadeOut(tween(100)) + slideOutVertically(tween(130)) { it / 2 },
        ) {
            val c = Cookies.colors
            val o = offer ?: return@AnimatedVisibility
            Column(Modifier.fillMaxWidth().background(c.background).barsPadding(ime = true)) {
                Hairline()
                Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (o.unsafe && o.matches.isEmpty()) {
                        // Before anything is typed, where you're looking.
                        Spacer(Modifier.width(16.dp))
                        Icon(Icons.Rounded.LockOpen, null, tint = c.danger, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Not secure: others on this network could read what you type here", style = MaterialTheme.typography.bodySmall, color = c.danger,
                            maxLines = 2, modifier = Modifier.weight(1f),
                        )
                        RoundIconButton(Icons.Rounded.Close, "Hide this", { controller.passwords.dismissOffer() }, tint = c.textTertiary, size = 44.dp, iconSize = 18.dp)
                        return@Row
                    }
                    RoundIconButton(Icons.Rounded.Key, "Passwords", { controller.openPasswords() }, tint = c.textSecondary, size = 46.dp)
                    Row(
                        Modifier.weight(1f).elastic(vertical = false).horizontalScroll(rememberScrollState()).padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (o.kind == "new") {
                            BarChip(Icons.Rounded.AutoAwesome, "Suggest strong password", null, accent = true) { controller.passwords.suggestStrong() }
                        }
                        // Your accounts' addresses, for the email box of any site's sign-in or sign-up.
                        o.accounts.forEach { a ->
                            BarChip(Icons.Rounded.AlternateEmail, a.email, a.provider.takeIf { it != app.cookies.browser.accounts.AccountProvider.OTHER }?.label) {
                                controller.passwords.fillEmail(a.email)
                            }
                        }
                        o.matches.take(6).forEach { m ->
                            BarChip(
                                Icons.Rounded.Person,
                                m.login.username.ifEmpty { "No username" },
                                if (m.exact) null else m.login.host.removePrefix("www."),
                            ) { controller.passwords.fill(m.login) }
                        }
                    }
                    RoundIconButton(Icons.Rounded.Close, "Hide saved passwords", { controller.passwords.dismissOffer() }, tint = c.textTertiary, size = 44.dp, iconSize = 18.dp)
                }
            }
        }
    }
}

@Composable
private fun BarChip(icon: ImageVector, text: String, detail: String?, accent: Boolean = false, onClick: () -> Unit) {
    val c = Cookies.colors
    val bg = if (accent) c.accent else c.surface
    val fg = if (accent) c.onAccent else c.text
    Row(
        Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(bg).pressable(onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (accent) fg else c.textSecondary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Spacer(Modifier.width(6.dp))
            Text(detail, style = MaterialTheme.typography.labelSmall, color = if (accent) fg.copy(alpha = 0.8f) else c.textTertiary, maxLines = 1)
        }
    }
}

