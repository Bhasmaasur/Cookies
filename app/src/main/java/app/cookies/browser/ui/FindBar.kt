package app.cookies.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.ui.theme.Cookies

/**
 * Find in page, as in Chrome: a bar over the toolbar with the search, "3/12", previous, next and
 * close. Every match is highlighted on the page and the current one is scrolled into view.
 */
@Composable
fun FindBar(controller: BrowserController) {
    val top = controller.settings.addressAtTop
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = controller.findOpen,
            modifier = Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter),
            enter = fadeIn(tween(140)) + slideInVertically(tween(180)) { if (top) -it / 2 else it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { if (top) -it / 2 else it / 2 },
        ) {
            FindBarContent(controller, top)
        }
    }
}

@Composable
private fun FindBarContent(controller: BrowserController, top: Boolean) {
    val c = Cookies.colors
    val start = controller.findQuery
    var field by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Searches as you type, a moment after the last key, so long pages don't stutter.
    LaunchedEffect(field.text) {
        if (field.text != controller.findQuery) {
            kotlinx.coroutines.delay(if (field.text.length < 3) 220 else 120)
            controller.find(field.text)
        }
    }
    Column(
        Modifier.fillMaxWidth().background(c.background)
            .barsPadding(status = top, navigation = !top, ime = !top),
    ) {
        if (!top) Hairline()
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(23.dp)).background(c.surface).padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = c.textTertiary, modifier = Modifier.padding(end = 8.dp))
                Box(Modifier.weight(1f)) {
                    if (field.text.isEmpty()) Text("Find in page", style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
                    BasicTextField(
                        value = field,
                        onValueChange = { field = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                        cursorBrush = SolidColor(c.accentStrong),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (field.text != controller.findQuery) controller.find(field.text) else controller.findNext(true)
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (field.text.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (controller.findCount == 0) "0/0" else "${controller.findIndex}/${controller.findCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (controller.findCount == 0 && controller.findQuery.isNotEmpty()) c.danger else c.textSecondary,
                    )
                }
            }
            RoundIconButton(Icons.Rounded.KeyboardArrowUp, "Previous match", { controller.findNext(false) }, enabled = controller.findCount > 0, size = 42.dp)
            RoundIconButton(Icons.Rounded.KeyboardArrowDown, "Next match", { controller.findNext(true) }, enabled = controller.findCount > 0, size = 42.dp)
            RoundIconButton(Icons.Rounded.Close, "Close find in page", { controller.closeFind() }, tint = c.textSecondary, size = 42.dp)
        }
        if (top) Hairline()
    }
}
