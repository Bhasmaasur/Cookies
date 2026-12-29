package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies

/** How big a folder's icon is. */
internal val FolderTile = 38.dp

/** The least height of its card. */
internal val FolderHeight = 72.dp

/**
 * A folder of settings: a card with one icon that says what it's about, which opens a page of its own. [holds] names a few of
 * the things inside, [state] says how they stand.
 */
@Composable
fun Folder(title: String, holds: String, state: String?, icon: ImageVector, color: Color, onOpen: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.appearIn().fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = 12.dp).clip(CardShape).background(c.surface).heightIn(min = FolderHeight)
            .tap(scaleTo = 1f, onClick = onOpen).padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, color = color, size = FolderTile)
        Spacer(Modifier.width(16.dp))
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
