package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies

/**
 * A folder of settings: a card with small pictures of what's in it, which opens a page of its own. [holds] names a few of
 * the things inside, [state] says how they stand.
 */
@Composable
fun Folder(title: String, holds: String, state: String?, onOpen: () -> Unit, picture: @Composable () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.appearIn().fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 12.dp).clip(CardShape).background(c.surface).heightIn(min = 72.dp)
            .tap(scaleTo = 1f, onClick = onOpen).padding(start = 14.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(c.fill), contentAlignment = Alignment.Center) { picture() }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            Text(holds, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 1.dp))
        }
        Spacer(Modifier.width(12.dp))
        if (state != null) Text(state, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = c.textTertiary, modifier = Modifier.size(18.dp))
    }
}

/** Up to four of the icons inside, small, as on a home screen's folder. */
@Composable
fun FolderIcons(icons: List<ImageVector>) = FolderGrid(icons.take(4)) { IconTile(it, size = 17.dp) }

/** The same with letters. */
@Composable
fun FolderLetters(letters: List<Pair<String, Color>>) = FolderGrid(letters.take(4)) { (letter, color) ->
    Box(Modifier.size(17.dp).clip(RoundedCornerShape(5.dp)).background(tileOf(color)), contentAlignment = Alignment.Center) {
        Text(letter, color = Color.White, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toSp() }, lineHeight = 12.sp, maxLines = 1)
    }
}

@Composable
private fun <T> FolderGrid(things: List<T>, one: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        things.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { pair.forEach { one(it) }; if (pair.size == 1) Spacer(Modifier.size(17.dp)) } }
    }
}
