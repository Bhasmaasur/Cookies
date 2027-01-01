package app.cookies.browser.downloads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class DownloadStatus { QUEUED, RUNNING, PAUSED, SAVING, COMPLETED, FAILED }

/** One piece of the file for the progress bar: where it starts, ends, and how far it got (0..1 of the file). */
data class SegmentBar(val start: Float, val end: Float, val reached: Float)

/** What the downloads screen shows for one download. Observable from Compose. */
class DownloadItem(
    val id: Long,
    url: String,
    fileName: String,
    val isStream: Boolean,
    val createdAt: Long,
    val referer: String?,
    val userAgent: String?,
    var nameLocked: Boolean,
    /** The private tabs it was started from; null for a normal download. */
    val session: PrivateSession? = null,
) {
    /** From a private tab: never written down, and not named where others may look. */
    val isPrivate get() = session != null
    var url by mutableStateOf(url)
    var fileName by mutableStateOf(fileName)
    var status by mutableStateOf(DownloadStatus.QUEUED)
    var totalBytes by mutableLongStateOf(-1L)
    var downloadedBytes by mutableLongStateOf(0L)
    var fraction by mutableFloatStateOf(-1f)
    var speed by mutableLongStateOf(0L)
    var connections by mutableIntStateOf(0)
    var partsDone by mutableIntStateOf(0)
    var partsTotal by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)
    /** It failed in a way that a newer download engine may solve. */
    var engineMayHelp by mutableStateOf(false)
    var contentUri by mutableStateOf<String?>(null)
    var mime by mutableStateOf<String?>(null)
    var bars by mutableStateOf<List<SegmentBar>>(emptyList())
    var completedAt by mutableLongStateOf(0L)

    /** Queued, and why it doesn't start yet; null when it's only waiting for its turn. */
    var waits by mutableStateOf<Waits?>(null)
    /** Not before this time (0: at once). */
    var startAt by mutableLongStateOf(0L)
    /** You said to go on with mobile data. */
    var anyNetwork = false
    /** This one waits for Wi-Fi, whatever the setting says. */
    var onlyWifi = false

    /** For page links read by yt-dlp: the quality picked ("v:720", "a:mp3"…); null for plain file links. */
    var site: String? = null
    /** What else was chosen for it (Advanced options). */
    var siteOptions: SiteOptions? = null
    /** [fileName] was chosen here, not to be replaced by the title the site gives. */
    var ownName = false
    /** Something that was left out, told when it's done ("Subtitles weren't available"). */
    var note: String? = null
    /** URL-encoded form fields, for a file that only comes as the answer to a POST. */
    var postBody: String? = null
    /**
     * The link that was tapped, when the browser handed over the address it redirected to: if that
     * address only worked once, the download starts again from the link.
     */
    var fallbackUrl: String? = null
    /** Fetch with one plain request (a "/dl/…" button: such links may count each visit or work once). */
    var singleRequest = false
    /** A file the page built (blob:): fetched through that page only. */
    var viaPage = false
    /** The tab to fetch through, when it matters (blob: files); not kept across restarts. */
    var pageTabId: Long? = null
    /** The video's picture, shown beside the name while it downloads. */
    var thumbUrl: String? = null
    /** Set while FFmpeg joins or converts the finished download. */
    var processing by mutableStateOf(false)

    val isActive get() = status == DownloadStatus.RUNNING || status == DownloadStatus.SAVING
    val etaSeconds: Long
        get() = if (speed > 0 && totalBytes > 0) ((totalBytes - downloadedBytes).coerceAtLeast(0) / speed) else -1
}
