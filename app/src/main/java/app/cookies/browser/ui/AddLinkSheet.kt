package app.cookies.browser.ui

import app.cookies.browser.downloads.PageFile
import app.cookies.browser.downloads.LinkKind
import app.cookies.browser.downloads.FileKind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.downloads.DownloadRepository
import app.cookies.browser.downloads.SiteException
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.shields.ResourceType
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private sealed interface LinkState {
    data object Idle : LinkState
    data class Looking(val firstRun: Boolean, val page: Boolean) : LinkState
    data class Found(val info: SiteInfo, val extras: List<PageFile>, val page: String?) : LinkState
    data class OneFile(val file: PageFile) : LinkState
    data class Files(val title: String?, val page: String, val files: List<PageFile>) : LinkState
    data class Magnet(val link: String) : LinkState
    data object Statuses : LinkState
    data class Problem(val message: String) : LinkState
}

/** File types that are plainly files: these skip the page reader and use the multi-connection engine. */
private val FILE_EXTENSIONS = setOf(
    "mp4", "mkv", "webm", "mov", "avi", "m4v", "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus",
    "zip", "rar", "7z", "tar", "gz", "xz", "apk", "apks", "xapk", "pdf", "epub", "doc", "docx", "xls", "xlsx",
    "ppt", "pptx", "jpg", "jpeg", "png", "gif", "webp", "iso", "img", "bin", "exe", "msi", "dmg", "deb", "torrent", "m3u8",
)

fun isPlainFileLink(url: String): Boolean {
    val path = url.toHttpUrlOrNull()?.encodedPath ?: return false
    val ext = path.substringAfterLast('/').substringAfterLast('.', "").lowercase()
    return ext in FILE_EXTENSIONS
}

/**
 * Add link: paste anything. A file link (photo, PDF, archive, .torrent …) downloads straight away
 * over many connections; a video page (YouTube, Instagram, X and 1,000+ sites) offers qualities;
 * any other page lists the photos, videos and files it holds; a magnet link goes to your torrent
 * app. WhatsApp statuses you've viewed can be saved from here too.
 */
@Composable
fun AddLinkSheet(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<LinkState>(LinkState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val trimmed = url.trim()
    val magnet = trimmed.startsWith("magnet:?", ignoreCase = true)
    val valid = magnet || trimmed.toHttpUrlOrNull() != null
    val plainFile = valid && !magnet && isPlainFileLink(trimmed)

    fun downloadAsFile() {
        val isStream = ResourceType.extensionOf(trimmed) == "m3u8"
        controller.startDownload(trimmed, android.webkit.URLUtil.guessFileName(trimmed, null, null), isStream, null, null, null, false)
        close()
    }

    fun look() {
        job?.cancel()
        if (magnet) { state = LinkState.Magnet(trimmed); return }
        state = LinkState.Looking(firstRun = false, page = false)
        job = scope.launch {
            val ua = DownloadRepository.DEFAULT_UA
            // First ask the server what the link is: a file downloads as it is.
            val kind = try { controller.linkInspector.inspect(trimmed, ua) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { null }
            if (kind is LinkKind.File) { state = LinkState.OneFile(kind.file); return@launch }
            val page = kind as? LinkKind.Page
            // A page: the video reader knows 1,000+ sites; whatever it can't read, the page scan may find.
            state = LinkState.Looking(firstRun = !controller.app.site.isReady, page = true)
            state = try {
                LinkState.Found(controller.app.site.probe(trimmed), page?.files.orEmpty(), page?.url)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                when {
                    page != null && page.files.isNotEmpty() -> LinkState.Files(page.title, page.url, page.files)
                    kind == null -> LinkState.Problem(
                        (e as? SiteException)?.message ?: "Couldn't reach that link. Check it, or try again in a moment.",
                    )
                    page?.isSignIn == true -> LinkState.Problem(
                        "That link opens a sign-in page. Open the site in Cookies and sign in, then try the link again.",
                    )
                    else -> LinkState.Problem("Nothing to download was found on that page")
                }
            }
        }
    }

    SheetTitle("Download from a link", "Paste any link: a photo, PDF, file, video page, magnet link, or a page with pictures on it.")
    Column(Modifier.padding(horizontal = 20.dp)) {
        FieldBox(url, { url = it; if (state !is LinkState.Looking) state = LinkState.Idle }, "https://… or magnet:?…", KeyboardType.Uri, minHeight = 56.dp)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QuietPill("Paste", {
                val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                url = Regex("""magnet:\?\S+""", RegexOption.IGNORE_CASE).find(text)?.value ?: UrlUtils.firstUrlIn(text) ?: text.trim()
                state = LinkState.Idle
            }, icon = Icons.Rounded.ContentPaste)
            Spacer(Modifier.width(8.dp))
            QuietPill("Status", {
                state = LinkState.Statuses
                if (controller.hasStatusFolder()) controller.loadStatuses() else controller.pickStatusFolder()
            }, icon = Icons.Rounded.PhotoLibrary)
            Spacer(Modifier.weight(1f))
            when {
                plainFile -> AccentPill("Download", { downloadAsFile() }, icon = Icons.Rounded.Download, enabled = valid)
                state is LinkState.Idle || state is LinkState.Problem || state is LinkState.Looking -> AccentPill(
                    "Find", { look() }, icon = Icons.Rounded.Search, enabled = valid && state !is LinkState.Looking,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    AnimatedContent(state, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "link") { s ->
        when (s) {
            LinkState.Idle -> Spacer(Modifier.height(2.dp))
            is LinkState.Looking -> Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), color = c.accentStrong, strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    when {
                        s.firstRun -> "Getting the download engine ready (first time only)…"
                        s.page -> "Reading the page…"
                        else -> "Checking the link…"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                )
            }
            is LinkState.Problem -> Column(Modifier.padding(horizontal = 20.dp)) {
                Text(s.message, style = MaterialTheme.typography.bodyMedium, color = c.danger)
                Spacer(Modifier.height(10.dp))
                Row { QuietPill("Save the link as a file", { downloadAsFile() }, icon = Icons.Rounded.Download) }
                Spacer(Modifier.height(14.dp))
            }
            is LinkState.Found -> Column {
                FoundCard(controller, s.info)
                if (s.extras.isNotEmpty() && s.page != null) FileList(controller, "Also on this page", s.page, s.extras, close)
            }
            is LinkState.OneFile -> FileList(controller, null, s.file.url, listOf(s.file), close)
            is LinkState.Files -> FileList(controller, s.title ?: "On this page", s.page, s.files, close)
            is LinkState.Magnet -> Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    "This is a torrent (magnet) link. Torrents are shared with other people's phones and computers, so they open in a torrent app.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row { AccentPill("Open in torrent app", { controller.openMagnet(s.link); close() }, icon = Icons.Rounded.Download) }
                Spacer(Modifier.height(14.dp))
            }
            LinkState.Statuses -> StatusPicker(controller)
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

/** Files found behind a link or on a page, each with its own Download, plus "all photos". */
@Composable
private fun FileList(controller: BrowserController, title: String?, referer: String, files: List<PageFile>, close: () -> Unit) {
    val c = Cookies.colors
    fun get(f: PageFile) = controller.startDownload(
        f.url, f.name, f.url.substringBefore('?').endsWith(".m3u8", true), referer.takeIf { it != f.url }, null, f.mime, false,
        fallbackUrl = f.linkUrl, singleRequest = f.byLabel,
    )
    val photos = files.filter { it.kind == FileKind.IMAGE }
    Column(Modifier.heightIn(max = 520.dp).elastic(atStart = false).verticalScroll(rememberScrollState())) {
        if (title != null || photos.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title ?: "", style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (photos.size > 1) QuietPill("All ${photos.size} photos", { photos.forEach { get(it) }; close() }, icon = Icons.Rounded.Download)
        }
        files.forEach { f ->
            Row(
                Modifier.fillMaxWidth().tap(scaleTo = ROW_PRESS) { get(f); if (files.size == 1) close() }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(c.raised), contentAlignment = Alignment.Center) {
                    val thumb by produceState<Bitmap?>(null, f.url) {
                        if (f.kind == FileKind.IMAGE) value = controller.app.grabNet.thumbnail(f.url, referer, DownloadRepository.DEFAULT_UA, 144)
                    }
                    val t = thumb
                    if (t != null) Image(t.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(iconFor(f.kind), null, tint = c.textSecondary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(labelFor(f.kind), f.bytes.takeIf { it > 0 }?.let { formatBytes(it) }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                    )
                }
                Icon(Icons.Rounded.Download, "Download", tint = c.accentStrong, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
    }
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
                if (tab == 0) "Video and sound are joined into one MP4" else "Saved as an audio file",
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
