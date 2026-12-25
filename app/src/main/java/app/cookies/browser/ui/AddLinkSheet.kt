package app.cookies.browser.ui

import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.downloads.DownloadRepository
import app.cookies.browser.downloads.FileKind
import app.cookies.browser.downloads.LinkFilter
import app.cookies.browser.downloads.LinkFormats
import app.cookies.browser.downloads.LinkKind
import app.cookies.browser.downloads.LinkInspector
import app.cookies.browser.downloads.PageFile
import app.cookies.browser.downloads.SiteException
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private sealed interface LinkState {
    data object Idle : LinkState
    data object Looking : LinkState
    data class Results(val url: String, val page: LinkKind.Page?) : LinkState
    data class OneFile(val file: PageFile) : LinkState
    data class Magnet(val link: String) : LinkState
    data object Statuses : LinkState
}

fun isPlainFileLink(url: String) = LinkFormats.direct(url)

/** Use the regular download prompt, including its rename option and app warning. */
internal fun linkPrompt(file: PageFile, page: String? = null): Sheet.DownloadPrompt {
    val stream = MediaDetector.classify(file.url, file.mime) == MediaKind.STREAM ||
        file.mime == "application/dash+xml"
    if (file.mime == "application/dash+xml") MediaDetector.noteDash(file.url)
    val referer = page?.toHttpUrlOrNull()?.let { from ->
        val target = file.url.toHttpUrlOrNull() ?: return@let null
        when {
            from.isHttps && !target.isHttps -> null
            from.scheme == target.scheme && from.host == target.host && from.port == target.port ->
                from.newBuilder().fragment(null).build().toString()
            else -> from.resolve("/")?.toString()
        }
    }
    return Sheet.DownloadPrompt(file.url, file.name, file.bytes, file.mime, referer, null, stream,
        fallbackUrl = file.linkUrl, singleRequest = file.byLabel || file.kind == FileKind.IMAGE)
}

@Composable
fun AddLinkSheet(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<LinkState>(LinkState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val trimmed = url.trim()
    val magnet = trimmed.startsWith("magnet:?", ignoreCase = true)
    val parsed = trimmed.toHttpUrlOrNull()
    val valid = magnet || (parsed != null && parsed.username.isEmpty() && parsed.password.isEmpty())
    val plainFile = valid && !magnet && isPlainFileLink(trimmed)

    fun reset(text: String) {
        job?.cancel()
        url = text
        state = LinkState.Idle
    }

    fun saveDirect() {
        val address = parsed ?: return
        val name = LinkFormats.name(address)
        controller.requestDownload(linkPrompt(PageFile(address.toString(), name, LinkFormats.kind(name))))
    }

    fun look() {
        focus.clearFocus()
        job?.cancel()
        if (magnet) { state = LinkState.Magnet(trimmed); return }
        if (SiteEngine.xAnimation(trimmed)) {
            state = LinkState.OneFile(PageFile(trimmed, LinkFormats.name(parsed ?: return), FileKind.VIDEO, mime = "video/mp4"))
            return
        }
        if (plainFile) { saveDirect(); return }
        state = LinkState.Looking
        job = scope.launch {
            val kind = try { controller.linkInspector.inspect(trimmed, DownloadRepository.DEFAULT_UA) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { null }
            ensureActive()
            state = if (kind is LinkKind.File) LinkState.OneFile(kind.file) else {
                val page = kind as? LinkKind.Page
                val live = controller.gifLinksForPage(page?.url ?: trimmed)
                val merged = LinkInspector.withLiveGifs(page ?: LinkKind.Page(trimmed, null, emptyList()), live)
                LinkState.Results(trimmed, merged.takeIf { page != null || it.files.isNotEmpty() })
            }
        }
    }

    SheetTitle("Download from a link", "Photos, GIFs, PDFs, videos, music or other files")
    Column(Modifier.padding(horizontal = 20.dp)) {
        FieldBox(url, ::reset, "Paste a web or magnet link", KeyboardType.Uri, minHeight = 56.dp)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QuietPill("Paste", {
                val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                val exact = text.takeIf { !it.any(Char::isWhitespace) && it.toHttpUrlOrNull() != null }
                reset(exact ?: Regex("""magnet:\?\S+""", RegexOption.IGNORE_CASE).find(text)?.value ?: UrlUtils.firstUrlIn(text) ?: text)
            })
            Spacer(Modifier.width(6.dp))
            QuietPill("Status", {
                job?.cancel()
                focus.clearFocus()
                state = LinkState.Statuses
                if (controller.hasStatusFolder()) controller.loadStatuses() else controller.pickStatusFolder()
            })
            Spacer(Modifier.weight(1f))
            if (state == LinkState.Idle || state == LinkState.Looking) {
                AccentPill(if (plainFile) "Download" else "Find", ::look, enabled = valid && state != LinkState.Looking)
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    when (val s = state) {
        LinkState.Idle -> Spacer(Modifier.height(2.dp))
        LinkState.Looking -> LinkProgress("Checking the link…")
        is LinkState.OneFile -> FileList(controller, null, listOf(s.file))
        is LinkState.Results -> key(s) { LinkResults(controller, s, ::saveDirect) }
        is LinkState.Magnet -> Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Open this magnet link in a torrent app to download it.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Spacer(Modifier.height(12.dp))
            AccentPill("Open in torrent app", { controller.openMagnet(s.link); close() }, icon = Icons.Rounded.Download)
            Spacer(Modifier.height(14.dp))
        }
        LinkState.Statuses -> StatusPicker(controller)
    }
}

@Composable
private fun LinkProgress(message: String) {
    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), color = Cookies.colors.accentStrong, strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Cookies.colors.textSecondary)
    }
}

/** Never put file results below a long, independently scrolling list of video qualities. */
@Composable
private fun LinkResults(controller: BrowserController, result: LinkState.Results, saveDirect: () -> Unit) {
    val page = result.page
    val files = page?.files.orEmpty()
    val xPost = SiteEngine.xPost(result.url)
    var video by remember { mutableStateOf(files.isEmpty() || (xPost && files.none {
        LinkFilter.of(it) == LinkFilter.GIFS || SiteEngine.xAnimation(it.url)
    })) }
    var requested by remember { mutableStateOf(video) }
    var info by remember { mutableStateOf<SiteInfo?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    // A page with photos or documents is useful immediately. Start the separate media
    // reader only if the user opens Video & audio, or there were no regular files.
    LaunchedEffect(requested) {
        if (requested) {
            try {
                info = controller.app.site.probe(result.url)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = when {
                    page?.isSignIn == true -> "This site asks you to sign in."
                    files.isNotEmpty() -> "No video or audio options found. Check Files."
                    page != null -> "No files found. For pages that load as you scroll, open the page and try Grabber."
                    else -> (e as? SiteException)?.message ?: "Couldn’t read this link. Check the address and try again."
                }
            }
        }
    }
    if (files.isNotEmpty() && page != null) {
        Segmented(listOf("Files (${files.size})", if (xPost) "GIF & video" else "Video & audio"), if (video) 1 else 0) {
            video = it == 1
            if (video) requested = true
        }
        Spacer(Modifier.height(10.dp))
        if (!video) {
            FileList(controller, page.url, files)
            return
        }
    }
    val found = info
    val error = problem
    when {
        found != null -> FoundCard(controller, found)
        error == null -> LinkProgress("Checking video and audio…")
        else -> Column(Modifier.padding(horizontal = 20.dp)) {
            Text(error, style = MaterialTheme.typography.bodyMedium, color = Cookies.colors.textSecondary)
            if (page == null) {
                Spacer(Modifier.height(10.dp))
                QuietPill("Download as a file", saveDirect, icon = Icons.Rounded.Download)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun iconFor(kind: FileKind) = when (kind) {
    FileKind.IMAGE -> Icons.Rounded.Image
    FileKind.VIDEO -> Icons.Rounded.Movie
    FileKind.AUDIO -> Icons.Rounded.MusicNote
    FileKind.DOCUMENT -> Icons.Rounded.Description
    FileKind.ARCHIVE -> Icons.Rounded.FolderZip
    FileKind.TORRENT -> Icons.Rounded.Hub
    FileKind.APP -> Icons.Rounded.Android
    FileKind.OTHER -> Icons.Rounded.InsertDriveFile
}

private fun labelFor(kind: FileKind) = when (kind) {
    FileKind.IMAGE -> "Photo"; FileKind.VIDEO -> "Video"; FileKind.AUDIO -> "Audio"; FileKind.DOCUMENT -> "Document"
    FileKind.ARCHIVE -> "Archive"; FileKind.TORRENT -> "Torrent file"; FileKind.APP -> "App"; FileKind.OTHER -> "File"
}

@Composable
internal fun LinkFileRows(files: List<PageFile>, save: (PageFile) -> Unit,
                          savePhotos: (List<PageFile>) -> Unit,
                          preview: suspend (PageFile) -> Bitmap?) {
    val c = Cookies.colors
    var filter by remember(files) { mutableStateOf<LinkFilter?>(null) }
    val groups = remember(files) { files.groupBy { LinkFilter.of(it) } }
    val rows = filter?.let { groups[it] } ?: files
    val photos = rows.filter { it.kind == FileKind.IMAGE }
    if (groups.size > 1) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (entry in listOf<LinkFilter?>(null) + LinkFilter.entries.filter { it in groups }) {
                val active = entry == filter
                Text(entry?.label ?: "All", color = if (active) c.onAccent else c.text,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) c.accent else c.raised)
                        .tap(buzz = Buzz.TICK) { filter = entry }.padding(horizontal = 14.dp, vertical = 11.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    key(filter) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            if (photos.size > 1) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                    QuietPill("Download ${photos.size} images", { savePhotos(photos) }, icon = Icons.Rounded.Download)
                }
            }
            items(rows, key = { it.url }) { f ->
                Row(
                    Modifier.fillMaxWidth().tap(scaleTo = ROW_PRESS) { save(f) }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(c.raised), contentAlignment = Alignment.Center) {
                        val thumb by produceState<Bitmap?>(null, f.url) {
                            if (f.kind == FileKind.IMAGE && !f.byLabel && f.previewAllowed) value = preview(f)
                        }
                        val t = thumb
                        if (t != null) Image(t.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(iconFor(f.kind), null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val label = when (LinkFilter.of(f)) {
                            LinkFilter.GIFS -> "GIF"
                            LinkFilter.PDF -> "PDF"
                            else -> labelFor(f.kind)
                        }
                        Text(listOfNotNull(label, f.bytes.takeIf { it > 0 }?.let { formatBytes(it) },
                            f.url.toHttpUrlOrNull()?.host).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.Download, "Download", tint = c.accentStrong, modifier = Modifier.size(22.dp))
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun FileList(controller: BrowserController, page: String?, files: List<PageFile>) {
    val loops = files.filter { SiteEngine.xAnimation(it.url) }.take(4)
    if (loops.isNotEmpty()) GifChoices(controller, loops.map { it.url }, "Animation")
    LinkFileRows(files, save = { controller.requestDownload(linkPrompt(it, page)) },
        savePhotos = { photos ->
            // The explicit, counted batch action is limited to pictures.
            photos.map { linkPrompt(it, page) }.filterNot { it.isApp }.forEach { p ->
                controller.startDownload(p.url, p.fileName, false, p.referer, p.userAgent, p.mime, false,
                    fallbackUrl = p.fallbackUrl, singleRequest = true)
            }
        }, preview = {
            if (page == null) null else controller.app.grabNet.thumbnail(
                it.url, linkPrompt(it, page).referer, DownloadRepository.DEFAULT_UA, 144)
        })
}

/** WhatsApp statuses you've viewed: tap to pick, then save them to Downloads. */
@Composable
private fun StatusPicker(controller: BrowserController) {
    val c = Cookies.colors
    val context = LocalContext.current
    val picked = remember { androidx.compose.runtime.mutableStateListOf<android.net.Uri>() }
    val files = controller.statuses
    Column(Modifier.padding(horizontal = 16.dp)) {
        when {
            !controller.hasStatusFolder() -> {
                Text(
                    "Statuses you've viewed in WhatsApp are kept on your phone. Pick WhatsApp's \u201c.Statuses\u201d folder once " +
                        "(Android/media/com.whatsapp/WhatsApp/Media/.Statuses) so Cookies can show them.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row { AccentPill("Choose folder", { controller.pickStatusFolder() }, icon = Icons.Rounded.PhotoLibrary) }
            }
            !controller.statusesLoaded -> CircularProgressIndicator(Modifier.size(18.dp), color = c.accentStrong, strokeWidth = 2.dp)
            files.isEmpty() -> Text(
                "No statuses yet. Watch some in WhatsApp, then come back.",
                style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 4.dp),
            )
            else -> {
                Column(Modifier.heightIn(max = 460.dp).elastic(atStart = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    files.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { f ->
                                val on = f.uri in picked
                                Box(
                                    Modifier.weight(1f).aspectRatio(0.75f).clip(RoundedCornerShape(12.dp)).background(c.raised)
                                        .border(if (on) 3.dp else 0.dp, if (on) c.accent else c.raised, RoundedCornerShape(12.dp))
                                        .tap(buzz = Buzz.TICK) { if (on) picked.remove(f.uri) else picked.add(f.uri) },
                                ) {
                                    val thumb by produceState<Bitmap?>(null, f.uri) {
                                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { statusThumb(context, f.uri, f.isVideo) }
                                    }
                                    thumb?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                    if (f.isVideo) Icon(Icons.Rounded.PlayCircle, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.align(Alignment.Center).size(30.dp))
                                    if (on) Icon(Icons.Rounded.CheckCircle, null, tint = c.accentStrong, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp))
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuietPill("Save all ${files.size}", { controller.saveStatuses(files.toList()) }, icon = Icons.Rounded.Download)
                    Spacer(Modifier.weight(1f))
                    AccentPill(
                        if (picked.isEmpty()) "Save" else "Save ${picked.size}",
                        { controller.saveStatuses(files.filter { it.uri in picked }); picked.clear() },
                        icon = Icons.Rounded.Download, enabled = picked.isNotEmpty(),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun GifChoices(controller: BrowserController, urls: List<String>, title: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        urls.forEachIndexed { i, url ->
            AccentPill(if (urls.size == 1) "Save as GIF" else "Save GIF ${i + 1}",
                { controller.saveAsGif(url, title) }, icon = Icons.Rounded.Download)
        }
        Text("Looping image · No sound · Up to 30 seconds", style = MaterialTheme.typography.bodySmall,
            color = Cookies.colors.textSecondary, modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun FoundCard(controller: BrowserController, info: SiteInfo) {
    val c = Cookies.colors
    val hasVideo = info.video.isNotEmpty()
    val hasAudio = info.audio.isNotEmpty()
    var tab by remember { mutableIntStateOf(if (hasVideo) 0 else 1) }
    var pick by remember { mutableIntStateOf(0) }
    val options = if (tab == 0) info.video else info.audio
    val chosen = options.getOrNull(pick) ?: options.firstOrNull()

    Column(Modifier.heightIn(max = 560.dp).elastic(atStart = false).verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            val thumb by produceState<Bitmap?>(null, info.thumbnail) {
                value = info.thumbnail?.let { controller.app.grabNet.thumbnail(it, null, DownloadRepository.DEFAULT_UA, 240) }
            }
            Box(
                Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                val t = thumb
                if (t != null) Image(t.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(if (info.isPlaylist) Icons.Rounded.PlaylistPlay else Icons.Rounded.Movie, null, tint = c.accentStrong)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(info.title, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                val meta = listOfNotNull(
                    info.site,
                    info.uploader,
                    info.durationSec.takeIf { it > 0 }?.let { clock(it) },
                    if (info.isPlaylist) "${info.entries.size} items" else null,
                ).joinToString(" · ")
                if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (info.animationUrls.isNotEmpty()) {
            GifChoices(controller, info.animationUrls, info.title)
        } else if (!info.isPlaylist && hasVideo && (info.durationSec in 1L..30L ||
                (info.durationSec == 0L && SiteEngine.xPost(info.url)))) {
            GifChoices(controller, listOf(info.url), info.title)
        }
        if (hasVideo && hasAudio) {
            Segmented(listOf("Video", "Audio"), tab) { tab = it; pick = 0 }
            Spacer(Modifier.height(10.dp))
        }
        options.forEachIndexed { i, o ->
            val on = o == chosen
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 3.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (on) c.accentSoft else c.raised)
                    .border(1.dp, if (on) c.accent else c.raised, RoundedCornerShape(14.dp))
                    .tap(buzz = Buzz.TICK) { pick = i }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (on) c.accent else c.textTertiary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (on) Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent)) }
                Spacer(Modifier.width(12.dp))
                Text(o.label, style = MaterialTheme.typography.bodyLarge, color = c.text)
                if (o.detail != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(o.detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                Spacer(Modifier.weight(1f))
                if (o.bytes > 0) Text("about ${formatBytes(o.bytes)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    tab == 1 -> "Saved as an audio file"
                    info.animationUrls.isNotEmpty() -> "Keep the original video"
                    else -> "Video and sound are joined into one MP4"
                },
                style = MaterialTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            AccentPill(
                if (info.isPlaylist) "Download all ${info.entries.size}" else "Download",
                { chosen?.let { controller.startSiteDownload(info, it) } },
                icon = Icons.Rounded.Download, enabled = chosen != null,
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}

private fun clock(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}


/**
 * A small preview of a status. The folder's own thumbnails aren't offered for WhatsApp's hidden
 * folder on many phones, so pictures are decoded at a small size and videos give their first frame.
 */
private fun statusThumb(context: android.content.Context, uri: android.net.Uri, video: Boolean): Bitmap? {
    val target = 360
    runCatching { context.contentResolver.loadThumbnail(uri, android.util.Size(target, target), null) }.getOrNull()?.let { return it }
    return if (video) runCatching {
        android.media.MediaMetadataRetriever().use { r ->
            r.setDataSource(context, uri)
            r.getScaledFrameAtTime(0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, target, target)
                ?: r.frameAtTime
        }
    }.getOrNull() else runCatching {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()
}
