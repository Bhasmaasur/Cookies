package app.cookies.browser.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Translate
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies

/** Which language, and what happens then. */
@Composable
internal fun TranslateSheet(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val tab = controller.current ?: return
    val s = controller.settings
    val context = androidx.compose.ui.platform.LocalContext.current
    val phone = remember { context.resources.configuration.locales.let { l -> (0 until l.size()).map { l[it] } } }
    var picked by remember { mutableStateOf(s.translateTo.ifEmpty { Translate.preferred(phone) }) }
    var all by remember { mutableStateOf(false) }
    val already = Translate.original(tab.url)
    val languages = remember { (listOf(picked, Translate.preferred(phone)) + Translate.LANGUAGES).distinct() }
    Column(Modifier.padding(bottom = 18.dp)) {
        SheetTitle("Translate this page", already?.let { UrlUtils.displayHost(it) } ?: UrlUtils.displayHost(tab.url))
        val (own, name) = remember(picked) { Translate.names(picked) }
        if (!all) Group { RowFrame(own, Modifier.tap(scaleTo = 1f) { all = true }, subtitle = name.takeIf { it != own }, icon = Icons.Rounded.Language) {
            Text("Change", style = MaterialTheme.typography.bodyMedium, color = c.accentStrong)
        } }
        else LazyColumn(Modifier.heightIn(max = 340.dp).padding(horizontal = PageMargin).padding(bottom = 14.dp).clip(CardShape)) {
            items(languages) { code ->
                val (o, n) = remember(code) { Translate.names(code) }
                RowFrame(o, Modifier.tap(buzz = Buzz.TICK, scaleTo = 1f) { picked = code; all = false }, subtitle = n.takeIf { it != o }) {
                    if (code == picked) Icon(Icons.Rounded.Check, "Chosen", tint = c.accentStrong, modifier = Modifier.size(20.dp))
                }
            }
        }
        Column(Modifier.padding(horizontal = PageMargin)) {
            MainButton("Translate", { controller.tools.translate(picked); close() }, icon = Icons.Rounded.Translate)
            if (already != null) { Spacer(Modifier.height(10.dp)); QuietPill("Show the original page", { controller.tools.showOriginal(); close() }, Modifier.fillMaxWidth()) }
            Text(
                "Google Translate does this: it opens the page for you and sees its address and text. You aren\u2019t signed in to the site there, so pages only you can see don\u2019t work.",
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 10.dp, end = 10.dp),
            )
        }
    }
}
