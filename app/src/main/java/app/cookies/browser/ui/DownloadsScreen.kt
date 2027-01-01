package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import app.cookies.browser.ui.icons.Icons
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.downloads.DownloadItem
import app.cookies.browser.downloads.DownloadStatus
import app.cookies.browser.downloads.DownloadRepository
import app.cookies.browser.downloads.MediaStoreSaver
import app.cookies.browser.downloads.Notifications
import app.cookies.browser.downloads.Waits
import app.cookies.browser.ui.theme.Cookies
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

/** What a download card can ask for. */
class DownloadActions(
    val pause: (Long) -> Unit,
    val resume: (Long) -> Unit,
    val open: (DownloadItem) -> Unit,
    val share: (DownloadItem) -> Unit,
    val copyLink: (String) -> Unit,
    val remove: (Long, Boolean) -> Unit,
    /** Shown under a download that a newer engine may solve. */
    val help: (@Composable (DownloadItem) -> Unit)? = null,
    /** Begins one that waits for Wi-Fi or its time. */
    val startNow: (Long) -> Unit = {},
    /** A preview picture for the row, when one can be had. */
    val thumbnail: suspend (DownloadItem) -> Bitmap? = { null },
)

@Composable
fun DownloadsScreen(controller: BrowserController) {
    val repo = controller.downloads
    val context = LocalContext.current
    val actions = remember(controller) {
        DownloadActions(
            pause = repo::pause, resume = repo::resume, startNow = repo::startNow,
            open = { controller.openDownload(repo.openIntent(it)) },
            share = { controller.openDownload(repo.shareIntent(it)) },
            copyLink = controller::copy,
            remove = repo::remove,
            help = { item -> EngineHelp(controller, Modifier.padding(top = 12.dp)) { repo.resume(item.id) } },
            thumbnail = { item ->
                val net = controller.picturesFor(item.session)
                item.thumbUrl?.let { net.thumbnail(it, null, DownloadRepository.DEFAULT_UA, 120) }
                    ?: net.downloadThumbnail(context, item.url, item.contentUri, item.mime, 120)
            },
        )
    }
    DownloadsContent(
        items = repo.items, actions = actions,
        onBack = { controller.closeScreen() },
        onAdd = { controller.sheet = Sheet.AddDownload },
        onClearFinished = repo::clearFinished,
        namesPrivate = { it.session != null && it.session === controller.sessionOf(controller.front) },
    )
}

@Composable
fun DownloadsContent(
    items: List<DownloadItem>,
    actions: DownloadActions,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onClearFinished: () -> Unit,
    /** Whether a private tab's download is named: only while the private tabs it's from are in front of you. */
    namesPrivate: (DownloadItem) -> Boolean = { false },
) {
    val (secret, normal) = items.partition { it.isPrivate }
    val state = rememberLazyListState()
    val px = with(LocalDensity.current) { 46.dp.toPx() }
    PageFrame(
        "Downloads", onBack, { state.titleGone(px) },
        actions = if (items.any { it.status == DownloadStatus.COMPLETED }) { { RoundIconButton(Icons.Rounded.DoneAll, "Clear finished from list", onClearFinished, size = 42.dp) } } else null,
        footer = { GlassCircle(Icons.Rounded.Add, "Download from a link", onAdd, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(18.dp), size = 58.dp) },
    ) { room ->
        LazyColumn(
            Modifier.fillMaxSize().elastic(), state,
            contentPadding = PaddingValues(top = room.calculateTopPadding(), bottom = room.calculateBottomPadding() + 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "title") { LargeTitle("Downloads") }
            if (items.isEmpty()) item(key = "none") {
                NothingHere(
                    "No downloads in progress",
                    "Finished files are saved to Downloads/${MediaStoreSaver.FOLDER} and aren't listed here. Tap a file link, long-press any link, or save a video from a page to start one.",
                    Modifier.padding(top = 50.dp),
                )
            }
            items(normal, key = { it.id }) { item -> DownloadCard(item, actions, Modifier.animateItem().padding(horizontal = PageMargin)) }
            if (secret.isNotEmpty()) item(key = "private") { GroupTitle("From private tabs", Modifier.padding(horizontal = PageMargin).padding(top = 14.dp)) }
            items(secret, key = { it.id }) { item -> DownloadCard(item, actions, Modifier.animateItem().padding(horizontal = PageMargin), named = namesPrivate(item)) }
        }
    }
}

@Composable
fun DownloadCard(
    item: DownloadItem, actions: DownloadActions, modifier: Modifier = Modifier,
    /** False: what a private tab downloads isn't told, only how far it is. */
    named: Boolean = true,
) {
    val c = Cookies.colors
    var menu by remember { mutableStateOf(false) }
    val done = item.status == DownloadStatus.COMPLETED
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape).background(c.surface)
            .tap(enabled = done, scaleTo = ROW_PRESS) { actions.open(item) }
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val thumb by produceState<Bitmap?>(null, item.url, item.contentUri, named) { value = if (named) actions.thumbnail(item) else null }
            val t = thumb
            if (t != null) {
                Image(
                    t.asImageBitmap(), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(44.dp / 3.2f)).background(c.accentSoft),
                )
            } else FileTypeIcon(if (named) item.fileName else "", item.mime.takeIf { named }, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (named) breakable(item.fileName) else Notifications.PRIVATE, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (named || item.status != DownloadStatus.FAILED) statusLine(item) else "Download failed", style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DownloadStatus.FAILED) c.danger else c.textSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            when (item.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED ->
                    if (item.status == DownloadStatus.QUEUED && (item.waits == Waits.WIFI || item.waits == Waits.LATER)) RoundIconButton(Icons.Rounded.PlayArrow, "Download now", { actions.startNow(item.id) }, tint = c.accentStrong)
                    else RoundIconButton(Icons.Rounded.Pause, "Pause", { actions.pause(item.id) }, tint = c.text)
                DownloadStatus.PAUSED -> RoundIconButton(Icons.Rounded.PlayArrow, "Resume", { actions.resume(item.id) }, tint = c.accentStrong)
                DownloadStatus.FAILED -> RoundIconButton(Icons.Rounded.Replay, "Try again", { actions.resume(item.id) }, tint = c.accentStrong)
                DownloadStatus.COMPLETED, DownloadStatus.SAVING -> {}
            }
            Box {
                RoundIconButton(Icons.Rounded.MoreVert, "More", { menu = true }, tint = c.textTertiary, size = 40.dp)
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (done) {
                        DropdownMenuItem(text = { Text("Open") }, onClick = tapped { menu = false; actions.open(item) })
                        DropdownMenuItem(text = { Text("Share") }, onClick = tapped { menu = false; actions.share(item) })
                    }
                    if (named) DropdownMenuItem(text = { Text("Copy download link") }, onClick = tapped { menu = false; actions.copyLink(item.url) })
                    DropdownMenuItem(text = { Text("Remove from list") }, onClick = tapped { menu = false; actions.remove(item.id, false) })
                    if (done) DropdownMenuItem(
                        text = { Text("Delete file", color = c.danger) },
                        onClick = tapped { menu = false; actions.remove(item.id, true) },
                    ) else DropdownMenuItem(
                        text = { Text("Cancel download", color = c.danger) },
                        onClick = tapped { menu = false; actions.remove(item.id, true) },
                    )
                }
            }
        }
        if (named && item.status == DownloadStatus.FAILED && item.engineMayHelp) actions.help?.invoke(item)
        val showBar = !done && !(item.status == DownloadStatus.FAILED && item.downloadedBytes == 0L)
        if (showBar) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.padding(end = 8.dp)) { SegmentedProgress(item) }
            if (item.status == DownloadStatus.RUNNING && item.connections > 1) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, null, tint = c.accentStrong, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${item.connections} connections", style = MaterialTheme.typography.labelSmall, color = c.accentStrong)
                }
            }
        }
    }
}

/** "1:00" the way this phone shows times. */
internal fun clockTime(at: Long): String = java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()))

private fun statusLine(item: DownloadItem): String {
    val sizes = if (item.totalBytes > 0) "${formatBytes(item.downloadedBytes)} of ${formatBytes(item.totalBytes)}" else formatBytes(item.downloadedBytes)
    return when (item.status) {
        DownloadStatus.QUEUED -> if (item.waits != null) listOfNotNull(
            when (item.waits!!) { Waits.NETWORK -> "Goes on when you\u2019re back online"; Waits.WIFI -> "Waiting for Wi-Fi"; Waits.LATER -> "Starts at " + clockTime(item.startAt) },
            sizes.takeIf { item.downloadedBytes > 0 },
        ).joinToString(" \u00b7 ") else if (item.site != null) "Waiting to start · ${app.cookies.browser.downloads.SiteEngine.labelFor(item.site!!)}" else "Waiting to start"
        DownloadStatus.RUNNING -> when {
            item.isStream && item.partsTotal > 0 -> buildString {
                append("Part ${item.partsDone} of ${item.partsTotal}")
                if (item.speed > 0) append(" · ${formatBytes(item.speed)}/s")
            }
            item.downloadedBytes == 0L && item.speed == 0L -> if (item.site != null) "Reading the page…" else "Connecting…"
            else -> buildString {
                append(sizes)
                if (item.speed > 0) append(" · ${formatBytes(item.speed)}/s")
                if (item.etaSeconds >= 0) append(" · ${formatDuration(item.etaSeconds)} left")
            }
        }
        DownloadStatus.PAUSED -> if (item.downloadedBytes > 0) "Paused · $sizes" else "Paused"
        DownloadStatus.SAVING -> when {
            !item.processing -> "Saving to Downloads…"
            item.site == app.cookies.browser.downloads.SiteEngine.GIF -> "Creating GIF…"
            item.site?.startsWith("a:") == true -> "Converting to ${item.site!!.substringAfter(':').uppercase()}…"
            else -> "Joining video and sound…"
        }
        DownloadStatus.COMPLETED -> "${formatBytes(item.totalBytes)} · Downloads/${MediaStoreSaver.FOLDER}"
        DownloadStatus.FAILED -> item.error ?: "Download failed"
    }
}

/**
 * The progress bar shows every connection's piece of the file filling in at once,
 * so you can watch the parallel download happen.
 */
@Composable
private fun SegmentedProgress(item: DownloadItem) {
    val c = Cookies.colors
    val bars = item.bars
    val known = item.fraction >= 0f
    val overall by animateFloatAsState(item.fraction.coerceAtLeast(0f), tween(450, easing = FastOutSlowInEasing), label = "overall")
    val running = item.status == DownloadStatus.RUNNING
    val shimmer = if (running && !known) {
        rememberInfiniteTransition(label = "indeterminate").animateFloat(-0.3f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "x").value
    } else 0f
    val fill = when (item.status) {
        DownloadStatus.PAUSED -> c.textTertiary
        DownloadStatus.FAILED -> c.danger.copy(alpha = 0.6f)
        else -> c.mark
    }
    Canvas(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))) {
        drawRect(c.fillStrong)
        when {
            !known && running -> {
                val w = size.width * 0.3f
                drawRoundRect(fill, topLeft = Offset(size.width * shimmer, 0f), size = Size(w, size.height), cornerRadius = CornerRadius(size.height / 2))
            }
            bars.size > 1 && !item.isStream -> {
                // Each connection fills its own slice of the file, side by side.
                for (b in bars) {
                    val x0 = b.start * size.width
                    val x1 = b.reached.coerceAtMost(b.end) * size.width
                    if (x1 > x0) drawRect(fill, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
                }
                for (b in bars) if (b.start > 0f) {
                    drawRect(c.surface, topLeft = Offset(b.start * size.width - 1f, 0f), size = Size(2f, size.height))
                }
            }
            else -> drawRect(fill, size = Size(size.width * overall, size.height))
        }
    }
}

/** Lets long file names wrap at their dots, dashes and underscores instead of mid-word. */
fun breakable(name: String): String {
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    return buildString(name.length + 8) { for (ch in base) { append(ch); if (ch == '-' || ch == '_' || ch == '.') append('\u200B') }; append(ext) }
}

/** A file's kind, as a coloured tile: films violet, sound red, pictures pink, documents blue. */
@Composable
fun FileTypeIcon(name: String, mime: String?, size: Dp) {
    val ext = name.substringAfterLast('.', "").lowercase()
    val m = mime ?: ""
    val (icon, color) = when {
        m.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "avi", "ts", "m4v") -> Icons.Rounded.Movie to Color(0xFF6A5CE8)
        m.startsWith("audio/") || ext in setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac") -> Icons.Rounded.Audiotrack to Color(0xFFF0453A)
        m.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "svg") -> Icons.Rounded.Image to Color(0xFFE8427C)
        ext == "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE0382E)
        ext in setOf("apk", "apks", "xapk") -> Icons.Rounded.Android to Color(0xFF2DB457)
        ext in setOf("zip", "rar", "7z", "tar", "gz", "tgz", "xz", "bz2", "iso") -> Icons.Rounded.Inventory2 to Color(0xFFB07A45)
        ext in setOf("doc", "docx", "txt", "md", "rtf", "odt", "epub", "xls", "xlsx", "csv", "ppt", "pptx") -> Icons.Rounded.Description to Color(0xFF1A7CF5)
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile to Color(0xFF83838A)
    }
    IconTile(icon, color = color, size = size)
}
