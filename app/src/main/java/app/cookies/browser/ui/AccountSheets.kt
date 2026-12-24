package app.cookies.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.accounts.AccountProvider
import app.cookies.browser.data.Account
import app.cookies.browser.data.AccountStore
import app.cookies.browser.ui.theme.Cookies

// ------------------------------------------------------------------ avatars

/** A service's badge: its name's letter on its colour (no logos are drawn). */
@Composable
fun ProviderBadge(provider: AccountProvider, size: Dp, ring: Color? = null) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(provider.color))
            .then(if (ring != null) Modifier.border(size / 12, ring, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            provider.letter, color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.5f).sp, lineHeight = (size.value * 0.5f).sp,
        )
    }
}

/**
 * An account's avatar: its picture, or its initials on its colour, with its service's letter at
 * the corner. With no account, the outline of a person (as Chrome shows when signed out).
 */
@Composable
fun AccountAvatar(controller: BrowserController, account: Account?, size: Dp, badge: Boolean = true) {
    val c = Cookies.colors
    if (account == null) {
        Icon(Icons.Rounded.AccountCircle, null, tint = c.textSecondary, modifier = Modifier.size(size))
        return
    }
    val photo = controller.accounts.photoOf(account) ?: controller.accounts.photos[account.id]
    Box(Modifier.size(size)) {
        Box(
            Modifier.size(size).clip(CircleShape).background(Color(AccountStore.COLORS[account.color.coerceIn(0, AccountStore.COLORS.size - 1)])),
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
            else Text(
                account.initials, color = Color.White, fontWeight = FontWeight.Medium,
                fontSize = (size.value * 0.4f).sp, lineHeight = (size.value * 0.4f).sp, maxLines = 1,
            )
        }
        if (badge && account.provider != AccountProvider.OTHER) {
            Box(Modifier.align(Alignment.BottomEnd)) { ProviderBadge(account.provider, size * 0.42f, ring = c.sheet) }
        }
    }
}

/**
 * The account button on the home page's toolbar, as in Chrome: your main account's avatar (a ring
 * shows it's signed in), or a person's outline before any account is added.
 */
@Composable
fun AccountButton(controller: BrowserController) {
    val c = Cookies.colors
    val main = controller.accounts.store.main
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .semantics { contentDescription = "Accounts" }
            .tap(onClickLabel = "Accounts") { controller.sheet = Sheet.Accounts },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .then(if (main?.signedIn == true) Modifier.border(1.6.dp, c.accent, CircleShape) else Modifier)
                .padding(if (main?.signedIn == true) 2.5.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            AccountAvatar(controller, main, if (main?.signedIn == true) 27.dp else if (main == null) 28.dp else 30.dp, badge = false)
        }
    }
}

// ------------------------------------------------------------------ the accounts sheet

@Composable
fun AccountsSheet(controller: BrowserController) {
    val c = Cookies.colors
    val store = controller.accounts.store
    val main = store.main
    val others = store.items.filter { it.id != main?.id }
    val s = controller.settings
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState()).animateContentSize()) {
        SheetTitle("Accounts", "Sign in once, and sites that ask you to sign in are a tap away")
        if (main == null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).appearIn()) {
                Text(
                    "Add the accounts you sign in with. Once you're signed in to one here, a site's \u201cSign in with Google, " +
                        "Microsoft or Apple\u201d only asks which account to use, and your email is offered when a site asks for it.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                ProviderGrid(selected = null) { controller.sheet = Sheet.AddAccount(it) }
            }
        } else {
            MainAccountCard(controller, main)
            others.forEach { a -> AccountRow(controller, a) }
            Row(
                Modifier.fillMaxWidth().appearIn().tap(scaleTo = ROW_PRESS) { controller.sheet = Sheet.AddAccount() }
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, null, tint = c.text, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text("Add another account", style = MaterialTheme.typography.bodyLarge, color = c.text)
            }
        }
        Spacer(Modifier.height(6.dp))
        SwitchRow(
            "Offer my emails in sign-in forms",
            "Above the keyboard when a site asks for your email (not in private tabs or with Tor)",
            s.offerAccountEmails, { s.offerAccountEmails = it },
        )
        Text(
            "Accounts stay on this phone. You sign in on each service's own page; Cookies keeps only the address and name " +
                "(and the password too, if you save it in Passwords).",
            style = MaterialTheme.typography.bodySmall, color = c.textTertiary,
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 22.dp),
        )
    }
}

@Composable
private fun MainAccountCard(controller: BrowserController, a: Account) {
    val c = Cookies.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).appearIn()
            .clip(RoundedCornerShape(22.dp)).background(c.surface)
            .tap(scaleTo = ROW_PRESS) { controller.sheet = Sheet.Account(a.id) }
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(controller, a, 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.name.isNotBlank() && a.email.isNotBlank()) {
                    Text(a.email, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SignInStatus(a)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!a.signedIn && a.provider != AccountProvider.OTHER) {
                AccentPill("Sign in", { controller.accounts.signIn(a) }, icon = Icons.AutoMirrored.Rounded.Login)
            }
            if (a.inbox != null) QuietPill("Inbox", { controller.accounts.openInbox(a) }, icon = Icons.Rounded.Inbox)
            if (a.provider.manageUrl != null) QuietPill("Account", { controller.accounts.manage(a) }, icon = Icons.Rounded.ManageAccounts)
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SignInStatus(a: Account) {
    val c = Cookies.colors
    val (dot, text) = when {
        a.provider == AccountProvider.OTHER -> null to "Email"
        a.signedIn -> Color(0xFF2E9E5B) to "${a.provider.label} \u00b7 Signed in"
        else -> c.textTertiary to "${a.provider.label} \u00b7 Not signed in"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        if (dot != null) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
    }
}

@Composable
private fun AccountRow(controller: BrowserController, a: Account) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().appearIn().tap(scaleTo = ROW_PRESS) { controller.sheet = Sheet.Account(a.id) }
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(controller, a, 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SignInStatus(a)
        }
    }
}

// ------------------------------------------------------------------ adding an account

/** The services to choose from, and "Other email" for any other address. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderGrid(selected: AccountProvider?, onPick: (AccountProvider) -> Unit) {
    val c = Cookies.colors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AccountProvider.entries.forEach { p ->
            val on = p == selected
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp))
                    .background(if (on) c.accent.copy(alpha = 0.16f) else c.surface)
                    .then(if (on) Modifier.border(1.5.dp, c.accent, RoundedCornerShape(22.dp)) else Modifier)
                    .tap(buzz = Buzz.TICK) { onPick(p) }
                    .padding(start = 6.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProviderBadge(p, 30.dp)
                Spacer(Modifier.width(8.dp))
                Text(if (p == AccountProvider.OTHER) "Other email" else p.label, style = MaterialTheme.typography.labelLarge, color = c.text)
            }
        }
    }
}

/**
 * Adding an account: pick the service (or type the address and it's picked for you), then its own
 * sign-in page opens in a new tab. The address is optional for a service: it's noticed as you sign
 * in, and offered above the keyboard on the service's page.
 */
@Composable
fun AddAccountSheet(controller: BrowserController, preset: AccountProvider?) {
    val c = Cookies.colors
    var provider by remember { mutableStateOf(preset) }
    var picked by remember { mutableStateOf(preset != null) }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    /** What was typed as the webmail; until then, the one Cookies knows for the address's domain. */
    var webmailTyped by remember { mutableStateOf<String?>(null) }
    val trimmed = email.trim()
    val emailOk = trimmed.isEmpty() || AccountProvider.looksLikeEmail(trimmed)
    // The address decides the service unless one was picked by hand.
    val byEmail = if (AccountProvider.looksLikeEmail(trimmed)) AccountProvider.forEmail(trimmed) else null
    val p = provider ?: byEmail
    val webmail = webmailTyped ?: AccountProvider.webmailFor(trimmed).orEmpty()
    val needsEmail = p == null || p == AccountProvider.OTHER
    val ready = p != null && emailOk && (!needsEmail || trimmed.isNotEmpty())
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState()).animateContentSize()) {
        SheetTitle("Add an account", "Sign in on the service's own page, in a new tab")
        Column(Modifier.padding(horizontal = 20.dp)) {
            ProviderGrid(selected = p) { provider = it; picked = true }
            Spacer(Modifier.height(10.dp))
            LabeledField(
                if (needsEmail) "Email address" else "Email address (optional)", email,
                { v ->
                    email = v
                    // An address from another service moves the choice there (a Gmail address to Google).
                    val e = v.trim()
                    if (AccountProvider.looksLikeEmail(e)) {
                        val owner = AccountProvider.forEmail(e)
                        if (!picked || (owner != AccountProvider.OTHER && provider != owner)) provider = owner
                    }
                },
                placeholder = when (p) {
                    AccountProvider.GOOGLE -> "you@gmail.com"
                    AccountProvider.MICROSOFT -> "you@outlook.com"
                    AccountProvider.APPLE -> "you@icloud.com"
                    AccountProvider.PROTON -> "you@proton.me"
                    AccountProvider.TUTA -> "you@tuta.com"
                    AccountProvider.ZOHO -> "you@zohomail.com"
                    AccountProvider.YAHOO -> "you@yahoo.com"
                    else -> "you@example.com"
                },
            )
            if (!emailOk) {
                Text("That doesn't look like an email address", style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(start = 4.dp))
            }
            LabeledField("Name (optional)", name, { name = it }, placeholder = "Shown on your account", keyboardType = KeyboardType.Text)
            AnimatedVisibility(p == AccountProvider.OTHER, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                LabeledField(
                    "Webmail address (optional)", webmail, { webmailTyped = it },
                    placeholder = "https://mail.example.com", keyboardType = KeyboardType.Uri,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when (p) {
                    null -> "Pick a service, or type your address."
                    AccountProvider.OTHER -> "Your address is offered when a site asks for your email" +
                        if (webmail.isNotBlank()) ", and its webmail opens from your account." else "."
                    else -> "${p.label}'s sign-in page opens in a new tab. Sign in there; Cookies notices when you're done."
                },
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                QuietPill("Cancel", { controller.sheet = Sheet.Accounts })
                AccentPill(
                    when (p) {
                        null, AccountProvider.OTHER -> "Add"
                        else -> "Sign in to ${p.label}"
                    },
                    {
                        val chosen = p ?: return@AccentPill
                        controller.accounts.add(chosen, trimmed, name, webmail.trim().takeIf { it.isNotEmpty() }?.let { w ->
                            if (w.startsWith("https://")) w else if (w.startsWith("http://")) null else "https://$w"
                        })
                    },
                    enabled = ready,
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

// ------------------------------------------------------------------ one account

@Composable
fun AccountSheet(controller: BrowserController, id: String) {
    val c = Cookies.colors
    val store = controller.accounts.store
    val a = store.get(id)
    if (a == null) { controller.sheet = Sheet.Accounts; return }
    var editing by remember { mutableStateOf(false) }
    var name by remember(a.id) { mutableStateOf(a.name) }
    var email by remember(a.id) { mutableStateOf(a.email) }
    var confirmRemove by remember { mutableStateOf(false) }
    val isMain = store.main?.id == a.id
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState()).animateContentSize()) {
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).appearIn(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.tap(onClickLabel = "Change picture") { controller.pickAccountPhoto(a.id) }) { AccountAvatar(controller, a, 84.dp) }
            Spacer(Modifier.height(10.dp))
            Text(a.title, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp))
            if (a.name.isNotBlank() && a.email.isNotBlank()) Text(a.email, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            SignInStatus(a)
        }
        AnimatedVisibility(editing, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                LabeledField("Name", name, { name = it }, keyboardType = KeyboardType.Text)
                LabeledField("Email address", email, { email = it })
                val ok = email.isBlank() || AccountProvider.looksLikeEmail(email.trim())
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    QuietPill("Cancel", { name = a.name; email = a.email; editing = false })
                    AccentPill("Save", {
                        store.update(a.copy(name = name.trim(), email = email.trim().lowercase()))
                        editing = false
                    }, enabled = ok)
                }
            }
        }
        if (a.provider != AccountProvider.OTHER) {
            if (a.signedIn) AccountAction(Icons.AutoMirrored.Rounded.Logout, "Sign out of ${a.provider.label}",
                if (a.provider.signOutUrl != null) "Signs out every ${a.provider.label} account in Cookies" else "On ${a.provider.label}'s page") {
                controller.accounts.signOut(a)
            }
            else AccountAction(Icons.AutoMirrored.Rounded.Login, if (a.signedInAt > 0) "Sign in again" else "Sign in", "On ${a.provider.label}'s own page") { controller.accounts.signIn(a) }
        }
        if (a.inbox != null) AccountAction(Icons.Rounded.Inbox, "Open inbox", null) { controller.accounts.openInbox(a) }
        if (a.provider.manageUrl != null) AccountAction(Icons.Rounded.ManageAccounts, "Manage your ${a.provider.label} account", null) { controller.accounts.manage(a) }
        if (!isMain) AccountAction(Icons.Rounded.StarOutline, "Show on the home page", "Make it your main account") { store.setMain(a.id) }
        else AccountAction(Icons.Rounded.Star, "Your main account", "Shown on the home page and offered first", enabled = false) {}
        if (!editing) AccountAction(Icons.Rounded.Edit, "Edit name and address", null) { editing = true }
        AccountAction(Icons.Rounded.PhotoLibrary, if (a.photo != null) "Change picture" else "Choose a picture", null) { controller.pickAccountPhoto(a.id) }
        if (a.provider != AccountProvider.OTHER && a.signedIn && a.email.isNotBlank()) {
            AccountAction(Icons.Rounded.AccountCircle, "Sync profile photo",
                "Open the account page. A matching photo can replace your current one.") { controller.accounts.refreshPicture(a) }
        }
        if (a.photo != null || (a.syncPhoto && a.provider != AccountProvider.OTHER)) AccountAction(Icons.Rounded.AccountCircle, "Use initials instead", "Stop syncing this picture") { controller.accounts.removePhoto(a.id) }
        AccountAction(Icons.Rounded.DeleteOutline, "Remove from Cookies", "Doesn't sign you out", tint = c.danger) { confirmRemove = true }
        Spacer(Modifier.height(16.dp))
    }
    if (confirmRemove) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${a.title}?") },
            text = { Text("It won't be offered in sign-in forms any more." + if (a.signedIn) " You stay signed in to ${a.provider.label} in Cookies until you sign out." else "") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = tapped { confirmRemove = false; controller.accounts.remove(a) }) { Text("Remove", color = c.danger) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = tapped { confirmRemove = false }) { Text("Cancel") } },
            containerColor = c.sheet,
        )
    }
}

@Composable
private fun AccountAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, detail: String?,
    tint: Color = Cookies.colors.textSecondary, enabled: Boolean = true, onClick: () -> Unit,
) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().appearIn().tap(enabled = enabled, scaleTo = ROW_PRESS, onClick = onClick).padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (tint == c.danger) c.danger else c.text)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Your main account or an invitation to add one in Accounts & passwords. */
@Composable
fun AccountsSettingsRow(controller: BrowserController) {
    val c = Cookies.colors
    val store = controller.accounts.store
    val main = store.main
    Row(
        Modifier.fillMaxWidth().appearIn().padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp)).background(c.surface)
            .tap(scaleTo = ROW_PRESS) { controller.sheet = Sheet.Accounts }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(controller, main, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(main?.title ?: "Add your accounts", style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    main == null -> "Google, Microsoft, Apple, Proton, Tuta, Zoho, Yahoo or any email: sign in to sites in a tap"
                    store.items.size > 1 -> "${store.items.size} accounts"
                    main.provider == AccountProvider.OTHER -> "Email account"
                    else -> "${main.provider.label} account" + if (main.signedIn) " \u00b7 Signed in" else ""
                },
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
