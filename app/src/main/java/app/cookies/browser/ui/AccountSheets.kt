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
import app.cookies.browser.ui.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.accounts.AccountProvider
import app.cookies.browser.data.Account
import app.cookies.browser.data.AccountStore
import app.cookies.browser.ui.theme.Cookies

// ------------------------------------------------------------------ avatars

/** A service's badge: its name's letter in a bead of glass of its colour (no logos are drawn). */
@Composable
fun ProviderBadge(provider: AccountProvider, size: Dp, ring: Color? = null) {
    Box(
        Modifier.size(size).filled(CircleShape, Color(provider.color))
            // The light falls in from the top left.
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.34f), Color.Transparent), Offset(this.size.width * 0.3f, this.size.height * 0.08f), this.size.width * 0.62f))
            }
            .then(if (ring != null) Modifier.border(size / 12, ring, CircleShape) else Modifier)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            provider.letter, color = Color.White, fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.46f).sp, lineHeight = (size.value * 0.46f).sp,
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
                .then(if (main?.signedIn == true) Modifier.border(1.8.dp, c.mark, CircleShape) else Modifier)
                .padding(if (main?.signedIn == true) 2.5.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            AccountAvatar(controller, main, if (main?.signedIn == true) 27.dp else if (main == null) 28.dp else 30.dp, badge = false)
        }
    }
}

// ------------------------------------------------------------------ what the account sheets are made of

/** What lies on a sheet's glass is thinner glass itself, so the light of the page comes through. Solid with glass off. */
@Composable
private fun paneColour(): Color {
    val c = Cookies.colors
    return when {
        !LocalGlassOn.current || !blurBehindAvailable() -> c.surface
        c.isDark -> Color.White.copy(alpha = 0.085f)
        else -> Color.White.copy(alpha = 0.58f)
    }
}

@Composable
private fun Modifier.pane(shape: Shape = CardShape): Modifier = this.clip(shape).background(paneColour()).glassEdge(shape)

/** Rows on one pane. */
@Composable
private fun Pane(modifier: Modifier = Modifier, inset: Dp = 16.dp, content: @Composable () -> Unit) =
    GroupCard(modifier.padding(start = PageMargin, end = PageMargin, bottom = 16.dp).glassEdge(CardShape), inset = inset, color = paneColour(), content = content)

/** A round button at the top of a sheet. */
@Composable
private fun PaneCircle(icon: ImageVector, says: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).pane(CircleShape).tap(onClickLabel = says, scaleTo = 0.92f, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, says, tint = Cookies.colors.text, modifier = Modifier.size(22.dp))
    }
}

/** The way back, and what the sheet is about. */
@Composable
private fun SheetBar(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.align(Alignment.CenterStart)) { PaneCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack) }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Cookies.colors.text, modifier = Modifier.semantics { heading() })
    }
}

/** A title and one sentence, in the middle. */
@Composable
private fun Headline(title: String, line: String, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(line, style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading), color = c.textSecondary, textAlign = TextAlign.Center)
    }
}

/** The services, as rows of glass beads with their names below. "Other" is for any other address. */
@Composable
private fun Services(onPick: (AccountProvider) -> Unit) {
    val c = Cookies.colors
    // With very large text, the names get more room.
    val across = if (LocalDensity.current.fontScale > 1.3f) 2 else 4
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).pane().padding(horizontal = 6.dp, vertical = 10.dp)) {
        AccountProvider.entries.chunked(across).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { p ->
                    Column(
                        Modifier.weight(1f).appearIn().tap(buzz = Buzz.TICK, scaleTo = 0.9f, ripple = false) { onPick(p) }.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProviderBadge(p, 56.dp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (p == AccountProvider.OTHER) "Other" else p.label, style = MaterialTheme.typography.labelMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** One line of a form: what it's for, and what you type. */
@Composable
private fun FormRow(label: String, value: String, onChange: (String) -> Unit, placeholder: String, keyboardType: KeyboardType = KeyboardType.Email) {
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.widthIn(min = 84.dp).padding(end = 12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value, onChange, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text), cursorBrush = SolidColor(c.accentStrong),
                keyboardOptions = KeyboardOptions(
                    capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
                    autoCorrectEnabled = false, keyboardType = keyboardType,
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics { contentDescription = label },
            )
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
        if (main == null) {
            // Nothing here yet: one thing to say, and one to do.
            Headline("Add your accounts", "Sign in once here. After that, signing in to websites takes just a tap.", Modifier.padding(top = 14.dp, bottom = 22.dp))
            Services { controller.sheet = Sheet.AddAccount(it) }
            StaysHere(Modifier.padding(top = 18.dp, bottom = 22.dp))
            return@Column
        }
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = PageMargin, top = 2.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Accounts", style = MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
            PaneCircle(Icons.Rounded.Add, "Add an account") { controller.sheet = Sheet.AddAccount() }
        }
        LaunchedEffect(Unit) { controller.accounts.findPictures() }
        MainAccountCard(controller, main)
        if (others.isNotEmpty()) Pane(inset = 72.dp) { others.forEach { a -> AccountRow(controller, a) } }
        Pane {
            SwitchRow(
                "Suggest my email", "Above the keyboard when a site asks for it. Never in private tabs or with Tor.",
                s.offerAccountEmails, { s.offerAccountEmails = it },
            )
        }
        StaysHere(Modifier.padding(top = 2.dp, bottom = 22.dp))
    }
}

/** Where the accounts are kept. */
@Composable
private fun StaysHere(modifier: Modifier = Modifier) {
    val c = Cookies.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 36.dp).appearIn(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Lock, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(5.dp))
        Text(
            "You sign in on each service\u2019s own page. Your name and address stay on this phone.",
            style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading), color = c.textSecondary, textAlign = TextAlign.Center,
        )
    }
}

/** The account the home page shows, with what you do most. */
@Composable
private fun MainAccountCard(controller: BrowserController, a: Account) {
    val c = Cookies.colors
    Column(
        Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = 16.dp).appearIn()
            .pane().tap(scaleTo = ROW_PRESS) { controller.sheet = Sheet.Account(a.id) }.padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(controller, a, 60.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.name.isNotBlank() && a.email.isNotBlank()) {
                    Text(a.email, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SignInStatus(a)
            }
        }
        val signIn = !a.signedIn && a.provider != AccountProvider.OTHER
        if (signIn || a.inbox != null || a.provider.manageUrl != null) Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (signIn) CardAction(Icons.AutoMirrored.Rounded.Login, "Sign in", first = true) { controller.accounts.signIn(a) }
            if (a.inbox != null) CardAction(Icons.Rounded.Inbox, "Inbox") { controller.accounts.openInbox(a) }
            if (a.provider.manageUrl != null) CardAction(Icons.Rounded.ManageAccounts, "Manage") { controller.accounts.manage(a) }
        }
    }
}

/** An icon with its word below, as wide as its neighbours. [first] is the one you most likely came for. */
@Composable
private fun RowScope.CardAction(icon: ImageVector, text: String, first: Boolean = false, onClick: () -> Unit) {
    val c = Cookies.colors
    val shape = RoundedCornerShape(18.dp)
    val ink = if (first) c.onMark else c.accentStrong
    Column(
        Modifier.weight(1f).then(if (first) Modifier.filled(shape, c.mark) else Modifier.clip(shape).background(c.fill))
            .tap(scaleTo = 0.95f, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SignInStatus(a: Account, address: Boolean = false) {
    val c = Cookies.colors
    val (dot, text) = when {
        a.provider == AccountProvider.OTHER -> null to if (address && a.name.isNotBlank()) a.email else "Email"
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
        Modifier.fillMaxWidth().appearIn().tap(scaleTo = 1f) { controller.sheet = Sheet.Account(a.id) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(controller, a, 40.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SignInStatus(a, address = true)
        }
    }
}

// ------------------------------------------------------------------ adding an account

/**
 * Adding an account: pick the service, then its own sign-in page opens. An address of another service
 * moves the choice there. The address is optional for a service: it's noticed as you sign
 * in, and offered above the keyboard on the service's page.
 */
@Composable
fun AddAccountSheet(controller: BrowserController, preset: AccountProvider?) {
    val c = Cookies.colors
    var provider by remember { mutableStateOf(preset) }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    /** What was typed as the webmail; until then, the one Cookies knows for the address's domain. */
    var webmailTyped by remember { mutableStateOf<String?>(null) }
    val p = provider
    val other = p == AccountProvider.OTHER
    val trimmed = email.trim()
    val emailOk = trimmed.isEmpty() || AccountProvider.looksLikeEmail(trimmed)
    val webmail = webmailTyped ?: AccountProvider.webmailFor(trimmed).orEmpty()
    val home: () -> Unit = { controller.sheet = Sheet.Accounts }
    Column(Modifier.elastic(atStart = false).verticalScroll(rememberScrollState()).animateContentSize()) {
        if (p == null) {
            SheetBar("Add an account", home)
            Services { provider = it }
            Spacer(Modifier.height(20.dp))
            return@Column
        }
        // Back to the services when they were asked for here; otherwise to the sheet they're on.
        SheetBar("", if (preset == null) ({ provider = null; email = ""; webmailTyped = null }) else home)
        Column(Modifier.fillMaxWidth().padding(horizontal = 36.dp).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProviderBadge(p, 72.dp)
            Spacer(Modifier.height(12.dp))
            Text(if (other) "Other email" else p.label, style = MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(
                if (other) "Offered when a site asks for your email." else "You sign in on ${p.label}\u2019s own page.",
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading), color = c.textSecondary, textAlign = TextAlign.Center,
            )
        }
        Pane {
            FormRow("Email", email, { v ->
                email = v
                // An address from another service moves the choice there (a Gmail address to Google).
                val e = v.trim()
                if (AccountProvider.looksLikeEmail(e)) AccountProvider.forEmail(e).let { if (it != AccountProvider.OTHER) provider = it }
            }, if (other) "you@example.com" else "Optional")
            FormRow("Name", name, { name = it }, "Optional", KeyboardType.Text)
            if (other) FormRow("Webmail", webmail, { webmailTyped = it }, "Optional", KeyboardType.Uri)
        }
        // Said once you've stopped typing, not at every letter on the way there.
        var wrong by remember { mutableStateOf(false) }
        LaunchedEffect(email) { wrong = false; if (!emailOk) { delay(1200); wrong = true } }
        if (wrong) Text(
            "That doesn\u2019t look like an email address", style = MaterialTheme.typography.bodySmall, color = c.danger,
            modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 14.dp),
        )
        MainButton(
            if (other) "Add" else "Sign in to ${p.label}",
            {
                controller.accounts.add(p, trimmed, name, webmail.trim().takeIf { it.isNotEmpty() }?.let { w ->
                    if (w.startsWith("https://")) w else if (w.startsWith("http://")) null else "https://$w"
                })
            },
            Modifier.padding(start = PageMargin, end = PageMargin, bottom = 18.dp), enabled = emailOk && (!other || trimmed.isNotEmpty()),
        )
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
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp).appearIn(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.tap(onClickLabel = "Change picture") { controller.pickAccountPhoto(a.id) }) { AccountAvatar(controller, a, 84.dp) }
            Spacer(Modifier.height(10.dp))
            Text(a.title, style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() })
            if (a.name.isNotBlank() && a.email.isNotBlank()) Text(a.email, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            SignInStatus(a)
        }
        AnimatedVisibility(editing, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column {
                Pane(Modifier.padding(top = 4.dp)) {
                    FormRow("Name", name, { name = it }, "Shown on your account", KeyboardType.Text)
                    FormRow("Email", email, { email = it }, "you@example.com")
                }
                val ok = email.isBlank() || AccountProvider.looksLikeEmail(email.trim())
                Row(Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    QuietPill("Cancel", { name = a.name; email = a.email; editing = false })
                    AccentPill("Save", {
                        controller.accounts.editDetails(a, name.trim(), email.trim().lowercase())
                        editing = false
                    }, enabled = ok)
                }
            }
        }
        Pane(inset = 62.dp) {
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
                if (a.provider == AccountProvider.GOOGLE) "Get it from your Google Account" else "Open the account page. A matching photo can replace your current one.") { controller.accounts.refreshPicture(a) }
        }
        if (a.photo != null || (a.syncPhoto && a.provider != AccountProvider.OTHER)) AccountAction(Icons.Rounded.AccountCircle, "Use initials instead", "Stop syncing this picture") { controller.accounts.removePhoto(a.id) }
        }
        Pane(inset = 62.dp) {
        AccountAction(Icons.Rounded.DeleteOutline, "Remove from Cookies", "Doesn't sign you out", tint = c.danger) { confirmRemove = true }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${a.title}?") },
            text = { Text("It won't be offered in sign-in forms any more." + if (a.signedIn) " You stay signed in to ${a.provider.label} in Cookies until you sign out." else "") },
            confirmButton = { TextButton(onClick = tapped { confirmRemove = false; controller.accounts.remove(a) }) { Text("Remove", color = c.danger) } },
            dismissButton = { TextButton(onClick = tapped { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AccountAction(
    icon: ImageVector, text: String, detail: String?,
    tint: Color = Cookies.colors.textSecondary, enabled: Boolean = true, onClick: () -> Unit,
) {
    val c = Cookies.colors
    RowFrame(
        text, Modifier.appearIn().tap(enabled = enabled, scaleTo = 1f, onClick = onClick), subtitle = detail, icon = icon,
        titleColor = if (tint == c.danger) c.danger else c.text,
    )
}

/** Your main account or an invitation to add one in Accounts & passwords. */
@Composable
fun AccountsSettingsRow(controller: BrowserController) {
    val c = Cookies.colors
    val store = controller.accounts.store
    val main = store.main
    Row(
        Modifier.fillMaxWidth().appearIn()
            .tap(scaleTo = 1f) { controller.sheet = Sheet.Accounts }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(controller, main, 52.dp)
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
