package app.cookies.browser.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.key
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * The address bar, opened: a full-screen search. The box is where your toolbar is, with the lines
 * starting right next to it: suggestions that follow what you type, and your own searches and sites if
 * you've asked for them (see [addressRows]).
 */
@Composable
fun AddressEditor(controller: BrowserController) {
    val from = if (controller.settings.addressAtTop) -1 else 1
    AnimatedVisibility(
        visible = controller.editingAddress,
        enter = fadeIn(tween(140)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { from * it / 24 },
        exit = fadeOut(tween(130)) + slideOutVertically(tween(160)) { from * it / 24 },
    ) {
        androidx.compose.runtime.key(controller.current?.id) { EditorContent(controller) }
    }
}

@Composable
private fun EditorContent(controller: BrowserController) {
    val c = Cookies.colors
    val tab = controller.current
    val initial = if (tab == null || tab.showingHome) "" else tab.shownUrl
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus(); controller.onAddressEditorOpened() }

    // The page's own address, still as it was: nothing typed yet.
    val typed = if (field.text == initial) "" else field.text
    val query = typed.trim()
    // What the search engine is asked: "explain " isn't "explain", it wants the next word.
    val ask = typed.trimStart().replace(Regex("\\s+"), " ")
    // Only with the optional early-connection setting enabled.
    LaunchedEffect(query) {
        if (query.length < 3 || tab?.isPrivate != false || !controller.settings.predictConnections) return@LaunchedEffect
        delay(250)
        val target = UrlUtils.fromInput(query, controller.settings.searchEngine)
        // A site's address being typed: its connection opens too (searches already have theirs).
        if (!target.startsWith(controller.settings.searchEngine.searchUrl("").substringBefore("?"))) {
            controller.preconnector.warm(target, controller.current?.isPrivate == true)
        }
    }
    // The engine's suggestions. The last ones stay until the next ones are there: the list never
    // blinks empty between two letters.
    var suggested by remember { mutableStateOf<List<String>?>(null) }
    var nothingBetter by remember { mutableStateOf(!controller.suggestionsOn) }
    LaunchedEffect(ask) {
        if (ask.isEmpty()) { suggested = null; nothingBetter = !controller.suggestionsOn; return@LaunchedEffect }
        val known = controller.knownSuggestions(ask)
        if (known != null) { suggested = known; nothingBetter = true; return@LaunchedEffect }
        delay(50) // two letters typed in one go are one question
        controller.fetchSuggestions(ask)?.let { suggested = it }
        nothingBetter = true
    }
    // No answer for a while (a slow connection): then what you typed is there to tap.
    LaunchedEffect(ask.isEmpty()) { if (ask.isNotEmpty()) { delay(700); nothingBetter = true } }

    val version = controller.history.version
    val mine = controller.settings.searchHistory
    val rows = remember(query, version, suggested, nothingBetter, controller.settings.searchEngine, tab?.isPrivate, mine) {
        addressRows(query, controller.settings.searchEngine, controller.history, suggested, nothingBetter, controller.current?.isPrivate == true, showHistory = mine)
    }
    val list = rememberLazyListState()
    LaunchedEffect(query) { list.scrollToItem(0) }
    // Going through the list puts the keyboard away, for a longer look; tap the box to get it back.
    val keyboard = LocalSoftwareKeyboardController.current
    val again = rememberCoroutineScope()
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start && (list.canScrollForward || list.canScrollBackward)) keyboard?.hide() }
    }
    var forgetting by remember { mutableStateOf<AddressRow?>(null) }
    // The engines to search with this once, above the keyboard while there are words to search for.
    val engines = controller.settings.searchRow
    val rowShown = engines.isNotEmpty() && UrlUtils.wordsIn(typed) != null
    var choosing by remember { mutableStateOf(false) }
    // On its side, a phone has room beside the box and none under it.
    val beside = LocalConfiguration.current.let { it.screenHeightDp < 480 && it.screenWidthDp >= 560 }
    val searchThere: (SearchEngine) -> Unit = { controller.searchOnce(typed, it) }

    val onTop = controller.settings.addressAtTop
    val box: @Composable () -> Unit = {
        // Glass on this screen's own ground: the toolbar it covers must not shine through.
        val ground = rememberLayerBackdrop()
        val glass = LocalGlassOn.current && glassSupported()
        Box {
            Box(Modifier.matchParentSize().then(if (glass) Modifier.layerBackdrop(ground) else Modifier).background(c.background))
            CompositionLocalProvider(LocalGlassBackdrop provides if (glass) ground else null) {
                SearchBox(controller, field, focus, onField = { field = it }) {
                    AnimatedVisibility(beside && rowShown, enter = fadeIn(tween(140)) + expandHorizontally(), exit = fadeOut(tween(110)) + shrinkHorizontally()) {
                        SearchRow(engines, searchThere, { choosing = true }, beside = true)
                    }
                }
            }
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding(),
    ) {
        if (onTop) box()
        SearchRowOver(
            rowShown && !beside, engines, onSearch = searchThere, onChoose = { choosing = true }, Modifier.weight(1f),
        ) { LazyColumn(
            Modifier.fillMaxSize().elastic(),
            state = list,
            // At the bottom the best line is the one next to the box, too.
            reverseLayout = !onTop,
            contentPadding = PaddingValues(top = 4.dp, bottom = if (rowShown && !beside) SearchRowRoom else 4.dp),
        ) {
            // Lines are places, not things: a new letter changes what they say, and nothing flies about.
            items(rows.size) { i ->
                val r = rows[i]
                Line(
                    r, query,
                    onClick = { controller.submit(r.value) },
                    onFill = { field = TextFieldValue(r.fill, TextRange(r.fill.length)); focus.requestFocus(); keyboard?.show() },
                    onHold = if (r.search != null || r.kind == AddressRow.Kind.SITE) ({ forgetting = r }) else null,
                )
            }
        } }
        if (!onTop) box()
    }

    if (choosing) SearchIconsSheet(controller.settings) {
        choosing = false
        // Back to typing, where you were.
        again.launch { delay(120); focus.requestFocus(); keyboard?.show() }
    }

    forgetting?.let { r ->
        AlertDialog(
            onDismissRequest = { forgetting = null },
            title = { Text(r.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Text("Remove this from your history?", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = tapped(Buzz.CONFIRM) {
                    forgetting = null
                    if (r.search != null) controller.history.forget(r.search) else controller.history.delete(r.value)
                }) { Text("Remove", color = c.danger) }
            },
            dismissButton = { TextButton(onClick = tapped { forgetting = null }) { Text("Cancel", color = c.textSecondary) } },
        )
    }
}

/** Back, the box, and a microphone while it's empty; [end] is what else goes beside it. */
@Composable
private fun SearchBox(controller: BrowserController, field: TextFieldValue, focus: FocusRequester, onField: (TextFieldValue) -> Unit, end: @Composable () -> Unit) {
    val c = Cookies.colors
    val context = LocalContext.current
    // Speech goes to the phone's voice service: not where nothing is meant to leave the phone.
    val hears = remember {
        controller.current?.isPrivate != true && !controller.settings.useTor &&
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(controller::submit)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", { controller.editingAddress = false }, size = BarHeight)
        Row(
            Modifier
                .weight(1f)
                .height(BarHeight)
                .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
                .padding(start = 19.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (field.text.isEmpty()) {
                    Text("Search or enter address", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary, maxLines = 1)
                }
                BasicTextField(
                    value = field,
                    onValueChange = onField,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                    cursorBrush = SolidColor(c.accentStrong),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go,
                        autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None,
                    ),
                    keyboardActions = KeyboardActions(onGo = { controller.submit(field.text) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (field.text.isNotEmpty()) {
                RoundIconButton(Icons.Rounded.Close, "Clear", { onField(TextFieldValue("")); focus.requestFocus() }, tint = c.textSecondary, size = 38.dp, iconSize = 20.dp)
            }
        }
        if (field.text.isEmpty() && hears) {
            GlassCircle(Icons.Rounded.Mic, "Search by voice", {
                runCatching {
                    voice.launch(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH),
                    )
                }.onFailure { controller.showMessage("Voice search didn't open") }
            }, size = BarHeight)
        }
        end()
    }
}

@Composable
private fun Line(r: AddressRow, query: String, onClick: () -> Unit, onFill: () -> Unit, onHold: (() -> Unit)?) {
    val c = Cookies.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .tap(scaleTo = 1f, onLongClick = onHold, onClick = onClick)
            .padding(start = 24.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when (r.kind) {
                AddressRow.Kind.SITE -> SiteIcon(UrlUtils.displayHost(r.value), null, 24.dp, corner = 7.dp)
                AddressRow.Kind.ADDRESS -> Icon(Icons.Rounded.Public, null, tint = c.textSecondary, modifier = Modifier.size(21.dp))
                AddressRow.Kind.RECENT -> Icon(Icons.Rounded.History, null, tint = c.textSecondary, modifier = Modifier.size(21.dp))
                else -> Icon(Icons.Rounded.Search, null, tint = c.textSecondary, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
            val plain = query.isEmpty() || (r.kind != AddressRow.Kind.RECENT && r.kind != AddressRow.Kind.SUGGESTED)
            val title = remember(r.title, query, plain) { if (plain) AnnotatedString(r.title) else emphasized(r.title, query) }
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = if (r.subtitle == null) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (r.subtitle != null) Text(r.subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (r.kind != AddressRow.Kind.TYPED && r.kind != AddressRow.Kind.ADDRESS) {
            RoundIconButton(Icons.Rounded.NorthWest, "Put \u201c${r.title}\u201d in the box", onFill, tint = c.textTertiary, iconSize = 19.dp)
        }
    }
}
