package app.cookies.browser.ui

import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import app.cookies.browser.downloads.ManyLinks
import app.cookies.browser.downloads.PageFile
import app.cookies.browser.downloads.PrivateSession
import app.cookies.browser.downloads.SiteException
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the sheet shows below the address. */
internal sealed interface LinkView {
    /** Video or audio, the quality and the button. */
    data object Compose : LinkView
    data object Files : LinkView
    data object Statuses : LinkView
}

/** The site and the file's name: what's in between rarely tells two links apart. */
internal fun shortLink(link: String): String = link.substringAfter("://").removePrefix("www.").let { l ->
    val name = l.substringBefore('?').trimEnd('/').substringAfterLast('/', "")
    if (l.length < 42 || name.isEmpty()) l else l.substringBefore('/') + "/\u2026/" + name
}

fun isPlainFileLink(url: String) = LinkFormats.direct(url)

/** Use the regular download prompt, including its rename option and app warning. */
internal fun linkPrompt(file: PageFile, page: String? = null, session: PrivateSession? = null): Sheet.DownloadPrompt {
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
        fallbackUrl = file.linkUrl, singleRequest = file.byLabel || file.kind == FileKind.IMAGE, session = session)
}

@Composable
fun AddLinkSheet(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val site = controller.app.site
    // Opened over a private tab, it reads and downloads as that tab's visitor.
    val session = remember { controller.sessionOf(controller.front) }
    val form = remember { LinkForm(controller.settings) }
    var url by remember { mutableStateOf("") }
    var pasted by remember { mutableStateOf("") }
    var view by remember { mutableStateOf<LinkView>(LinkView.Compose) }
    /** The media engine: null while it unpacks, then its version, or why it can't start. */
    var engine by remember { mutableStateOf<Result<String>?>(null) }
    var page by remember { mutableStateOf<LinkKind.Page?>(null) }
    var file by remember { mutableStateOf<PageFile?>(null) }
    var info by remember { mutableStateOf<SiteInfo?>(null) }
    var trouble by remember { mutableStateOf<String?>(null) }
    /** The engine couldn't read it, but a newer one may. */
    var engineMayHelp by remember { mutableStateOf(false) }
    /** Counts up to read the same link again. */
    var again by remember { mutableStateOf(0) }
    var reading by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var complaint by remember { mutableStateOf<String?>(null) }

    // Several at once: a list from a message or a note.
    var many by remember { mutableStateOf<List<String>>(emptyList()) }
    val link = if (many.isEmpty()) url.trim() else ""
    val magnet = link.startsWith("magnet:?", ignoreCase = true)
    val parsed = link.toHttpUrlOrNull()
    val valid = magnet || (parsed != null && parsed.username.isEmpty() && parsed.password.isEmpty() && '.' in parsed.host)
    val loop = SiteEngine.xAnimation(link)
    val direct = valid && !magnet && !loop && isPlainFileLink(link)
    val inList = LinkTarget.videoInList(link)
    /** The one video, or the whole list it's in. */
    val target = LinkTarget.of(link, form.playlist && inList)

    fun change(text: String) {
        url = text
        many = ManyLinks.read(text)
        view = LinkView.Compose
        complaint = null
    }

    LaunchedEffect(Unit) {
        engine = try { site.ensureReady(); Result.success(site.version()) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        // Loaded by the time there's a link.
        if (engine?.isSuccess == true) runCatching { site.warm() }
    }
    DisposableEffect(Unit) { onDispose { site.rest() } }
    // Back leaves the files or statuses first, and only then the sheet.
    BackHandler { if (view != LinkView.Compose) view = LinkView.Compose else close() }

    LookForEngineQuietly(controller)

    // The link is read as soon as it's there: the page itself for its files, and the media engine for its video.
    LaunchedEffect(target, valid, again) {
        page = null; file = null; info = null; trouble = null; engineMayHelp = false; reading = false
        if (!valid || magnet || loop || direct) return@LaunchedEffect
        // Typed by hand: not until you've stopped.
        kotlinx.coroutines.delay(if (link == pasted) 100L else 1_200L)
        reading = true
        try {
            kotlinx.coroutines.coroutineScope {
                val media = launch {
                    try {
                        info = site.probe(target, session)
                        // For the download that's likely to follow.
                        launch { runCatching { site.warm() } }
                    }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) {
                        engineMayHelp = (e as? SiteException)?.engineMayHelp == true
                        trouble = (e as? SiteException)?.message ?: "Couldn’t read this link. Check the address and try again."
                    }
                }
                val kind = try { controller.inspectorFor(session).inspect(target, DownloadRepository.DEFAULT_UA) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { null }
                when (kind) {
                    is LinkKind.File -> { file = kind.file; media.cancel() }
                    is LinkKind.Page -> page = kind
                    null -> {}
                }
                media.join()
            }
        } finally { reading = false }
    }

    fun add() {
        focus.clearFocus()
        form.problem(controller.settings.useTor)?.let { complaint = it; return }
        complaint = null
        val list = form.playlist || LinkTarget.looksLikeList(target)
        val known = info
        form.remember(controller.settings)
        if (known != null || !list) {
            controller.queueLink(target, known, form.spec, form.options, form.range.takeIf { form.playlist }, page?.title?.takeIf { page?.isSignIn != true }, session = session)
            return
        }
        // Many videos: which ones has to be known before they can be queued.
        adding = true
        scope.launch {
            try {
                controller.queueLink(target, site.probe(target, session), form.spec, form.options, form.range.takeIf { form.playlist }, session = session)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                complaint = (e as? SiteException)?.message ?: "Couldn’t read this playlist. Try again."
            } finally { adding = false }
        }
    }

    fun showFiles() {
        focus.clearFocus()
        val address = page?.url ?: target
        scope.launch {
            // What's open in the browser at this address can show more than the page's own text.
            val live = controller.gifLinksForPage(address)
            page = LinkInspector.withLiveGifs(page ?: LinkKind.Page(address, null, emptyList()), live)
            view = LinkView.Files
        }
    }

    LinkSheetTop(view) { view = LinkView.Compose }
    Column(
        Modifier.elastic(atStart = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (view == LinkView.Compose) LinkAddress(url, ::change) {
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            if (ManyLinks.read(text).isNotEmpty()) { change(text); return@LinkAddress }
            val exact = text.takeIf { !it.any(Char::isWhitespace) && it.toHttpUrlOrNull() != null }
            pasted = exact ?: Regex("""magnet:\?\S+""", RegexOption.IGNORE_CASE).find(text)?.value ?: UrlUtils.firstUrlIn(text) ?: text
            change(pasted)
        }
        val files = page?.files.orEmpty()
        when {
            view == LinkView.Statuses -> Plain {
                StatusPicker(controller)
            }
            many.isNotEmpty() -> {
                Text("${many.size} links", style = MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(horizontal = 6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.fill).heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    many.forEach { l -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(shortLink(l), style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        RoundIconButton(Icons.Rounded.Close, "Leave this one out", { many = many - l; if (many.size == 1) change(many[0]) }, size = 38.dp, iconSize = 17.dp, tint = c.textSecondary)
                    } }
                }
                WideButton("Download ${many.size} files", true) {
                    focus.clearFocus()
                    form.problem(controller.settings.useTor)?.let { complaint = it } ?: controller.downloadMany(many, form.spec, form.options, session)
                }
                complaint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.danger, modifier = Modifier.padding(horizontal = 6.dp)) }
            }
            magnet -> {
                Text("Open this magnet link in a torrent app to download it.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 6.dp))
                Row { AccentPill("Open in torrent app", { controller.openMagnet(link); close() }, icon = Icons.Rounded.Download) }
            }
            loop && parsed != null -> Plain { FileList(controller, null, listOf(PageFile(link, LinkFormats.name(parsed), FileKind.VIDEO, mime = "video/mp4")), session) }
            direct && parsed != null -> {
                val name = LinkFormats.name(parsed)
                val f = PageFile(parsed.toString(), name, LinkFormats.kind(name))
                Plain { FileList(controller, null, listOf(f), session) }
                WideButton("Download file", true) { controller.requestDownload(linkPrompt(f, session = session)) }
            }
            file != null -> Plain { FileList(controller, null, listOf(file!!), session) }
            view == LinkView.Files -> Plain {
                if (files.isEmpty()) Text(
                    "No files found. For pages that load as you scroll, open the page and try Grabber.",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(horizontal = 6.dp),
                ) else FileList(controller, page?.url, files, session)
            }
            else -> {
                val failure = trouble?.takeIf { info == null && !reading }
                val status = when {
                    complaint != null -> complaint!!
                    adding -> "Reading the playlist…"
                    reading && info == null -> if (LinkTarget.looksLikeList(target) || form.playlist) "Reading the link…" else "Reading the link… You can start without waiting."
                    failure != null -> when {
                        page?.isSignIn == true -> "This site asks you to sign in. Sign in on the page in Cookies, then try again."
                        files.isNotEmpty() -> "No video or audio here, but there ${if (files.size == 1) "is 1 file" else "are ${files.size} files"}."
                        else -> failure
                    }
                    engine == null -> "Getting the download engine ready…"
                    engine!!.isFailure -> engine!!.exceptionOrNull()?.message ?: "The download engine couldn't start"
                    else -> "yt-dlp ${site.version()} ready"
                }
                LinkComposer(
                    form,
                    LinkFacts(
                        info, busy = adding || (reading && info == null && complaint == null), status = status,
                        failed = complaint != null || failure != null || engine?.isFailure == true,
                        canAdd = valid && !adding && engine?.isFailure != true && (failure == null || page?.isSignIn == true), inList = inList,
                        // The page itself is there long before the engine has worked out its video.
                        glimpse = page?.takeIf { reading && info == null && !it.isSignIn }?.let { p ->
                            // Without a picture it's likely a page that only says who runs the site.
                            val picture = p.files.firstOrNull { f -> f.kind == FileKind.IMAGE && f.previewAllowed }?.url
                            if (picture == null) null else p.title?.let { LinkGlimpse(it, parsed?.host?.removePrefix("www."), picture) }
                        },
                    ),
                    picture = { controller.picturesFor(session).thumbnail(it, null, DownloadRepository.DEFAULT_UA, 240) },
                    loops = { found -> Loops(controller, found, session) }, add = ::add,
                )
                val newer = if (app.cookies.browser.BuildConfig.PLAY_BUILD) null else controller.app.engineUpdater.state
                if (failure != null && engineMayHelp && page?.isSignIn != true) EngineHelp(controller) { again++ }
                else if (newer is app.cookies.browser.updates.EngineState.Available && !newer.release.early && !reading)
                    QuietPill("Update engine to ${newer.release.label}", { controller.app.engineUpdater.update() }, icon = Icons.Rounded.SystemUpdateAlt)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The page couldn't even be opened as one: it may be a file all the same.
                    if (failure != null && page == null && parsed != null) QuietPill("Download as a file", {
                        val name = LinkFormats.name(parsed)
                        controller.requestDownload(linkPrompt(PageFile(parsed.toString(), name, LinkFormats.kind(name)), session = session))
                    }, icon = Icons.Rounded.Download)
                    else if (valid) QuietPill(if (files.isEmpty()) "Find files" else "See ${files.size} ${if (files.size == 1) "file" else "files"}", ::showFiles, icon = Icons.Rounded.Description)
                    QuietPill("WhatsApp Status", {
                        focus.clearFocus()
                        view = LinkView.Statuses
                        if (controller.hasStatusFolder()) controller.loadStatuses() else controller.pickStatusFolder()
                    }, icon = Icons.Rounded.PhotoLibrary)
                }
            }
        }
    }
}

/** What the sheet is about; on the pages inside it, with the way back in front. */
@Composable
internal fun LinkSheetTop(view: LinkView, back: () -> Unit) {
    if (view == LinkView.Compose) {
        SheetTitle("Download from a link", "Videos, music, photos, GIFs, PDFs or other files")
        return
    }
    val c = Cookies.colors
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 24.dp, top = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", back, Modifier.background(c.fill, androidx.compose.foundation.shape.CircleShape), size = 48.dp, iconSize = 26.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).tap(scaleTo = 1f, onClick = back)) {
            Text(if (view == LinkView.Files) "Files on this page" else "WhatsApp Status", style = MaterialTheme.typography.headlineSmall, color = c.text)
            Text("Back to the link", style = MaterialTheme.typography.bodySmall, color = c.accentStrong)
        }
    }
}

@Composable
private fun Plain(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth()) { content() }

/** X's animations, and clips short enough to be one. */
@Composable
private fun Loops(controller: BrowserController, info: SiteInfo, session: PrivateSession?) {
    if (info.animationUrls.isNotEmpty()) GifChoices(controller, info.animationUrls, info.title, session)
    else if (!info.isPlaylist && info.video.isNotEmpty() && (info.durationSec in 1L..30L || (info.durationSec == 0L && SiteEngine.xPost(info.url))))
        GifChoices(controller, listOf(info.url), info.title, session)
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
    val side = 6.dp // the sheet has margins of its own
    var filter by remember(files) { mutableStateOf<LinkFilter?>(null) }
    val groups = remember(files) { files.groupBy { LinkFilter.of(it) } }
    val rows = filter?.let { groups[it] } ?: files
    val photos = rows.filter { it.kind == FileKind.IMAGE }
    if (groups.size > 1) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (entry in listOf<LinkFilter?>(null) + LinkFilter.entries.filter { it in groups }) {
                val active = entry == filter
                Text(entry?.label ?: "All", color = if (active) c.onMark else c.text,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) c.mark else c.fill)
                        .tap(buzz = Buzz.TICK) { filter = entry }.padding(horizontal = 14.dp, vertical = 11.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    key(filter) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            if (photos.size > 1) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = side, vertical = 4.dp)) {
                    QuietPill("Download ${photos.size} images", { savePhotos(photos) }, icon = Icons.Rounded.Download)
                }
            }
            items(rows, key = { it.url }) { f ->
                Row(
                    Modifier.fillMaxWidth().tap(scaleTo = ROW_PRESS) { save(f) }.padding(horizontal = side, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)).background(c.fill), contentAlignment = Alignment.Center) {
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
private fun FileList(controller: BrowserController, page: String?, files: List<PageFile>, session: PrivateSession?) {
    val loops = files.filter { SiteEngine.xAnimation(it.url) }.take(4)
    if (loops.isNotEmpty()) GifChoices(controller, loops.map { it.url }, "Animation", session)
    LinkFileRows(files, save = { controller.requestDownload(linkPrompt(it, page, session)) },
        savePhotos = { photos ->
            // The explicit, counted batch action is limited to pictures.
            photos.map { linkPrompt(it, page, session) }.filterNot { it.isApp }.forEach { p ->
                controller.startDownload(p.url, p.fileName, false, p.referer, p.userAgent, p.mime, false,
                    fallbackUrl = p.fallbackUrl, singleRequest = true, session = session)
            }
        }, preview = {
            if (page == null) null else controller.picturesFor(session).thumbnail(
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
    Column(Modifier.fillMaxWidth()) {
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
private fun GifChoices(controller: BrowserController, urls: List<String>, title: String, session: PrivateSession?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp)) {
        urls.forEachIndexed { i, url ->
            AccentPill(if (urls.size == 1) "Save as GIF" else "Save GIF ${i + 1}",
                { controller.saveAsGif(url, title, session) }, icon = Icons.Rounded.Download)
        }
        Text("Looping image · No sound · Up to 30 seconds", style = MaterialTheme.typography.bodySmall,
            color = Cookies.colors.textSecondary, modifier = Modifier.padding(vertical = 8.dp))
    }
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
