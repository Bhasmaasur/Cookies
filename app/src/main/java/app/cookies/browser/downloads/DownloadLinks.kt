package app.cookies.browser.downloads

/**
 * Download buttons whose address doesn't name the file: "/dl/abc123", "/download?id=5",
 * "/get/file". Libraries, journals, forums and file hosts make them; their text names the file
 * instead ("EPUB, 545 KB", "Download PDF"). The page scan in grabber/GrabScript.kt applies the
 * same rule in the page.
 */
object DownloadLinks {
    private val FORMAT = Regex(
        """(^|[^a-z0-9])(epub|pdf|mobi|azw3|azw|kfx|fb2|djvu|cbz|cbr|lit|prc|docx|doc|rtf|odt|txt|zip|rar|7z|apk|xapk|mp3|m4a|flac|mp4|mkv|torrent|gif|png|jpe?g|webp|avif|heic|svg|csv|xlsx|xls|pptx|ppt|json|wav|ogg|tar|gz)(?![a-z0-9])""",
        RegexOption.IGNORE_CASE,
    )
    private val SIZE_WORDS = Regex("""\d+(?:[.,]\d+)?\s?(?:[kmgt]i?b|bytes|[кмг]б)(?![a-z])""", RegexOption.IGNORE_CASE)
    private val DOWNLOAD_ADDRESS = Regex(
        """(^|/)(dl|download|downloads|get|getfile|file|files|attachment|attachments|fetch)(/|$|\?)|[?&](download|dl|attachment|get)=""",
        RegexOption.IGNORE_CASE,
    )
    private val DOWNLOAD_WORD = Regex("""download|скачать|descargar|télécharger|herunterladen|baixar|scarica""", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("\\s+")
    private val NOT_IN_NAMES = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]")
    private val SIZE = Regex("""(\d+(?:[.,]\d+)?)\s?([kmgt]?)i?b(?![a-z])""", RegexOption.IGNORE_CASE)

    /**
     * The format a link's text names ("epub"), when the text also gives a size or says "download",
     * or the address ([pathAndQuery]) looks like a download. Null for ordinary links ("PDF guide").
     */
    fun formatNamed(text: String, pathAndQuery: String, className: String = ""): String? {
        val label = text.replace(SPACES, " ").trim()
        if (label.isEmpty() || label.length > 80) return null
        val format = FORMAT.find(label)?.groupValues?.get(2)?.lowercase() ?: return null
        val looksLikeDownload = SIZE_WORDS.containsMatchIn(label) || DOWNLOAD_ADDRESS.containsMatchIn(pathAndQuery) ||
            DOWNLOAD_WORD.containsMatchIn("$label $className")
        return format.takeIf { looksLikeDownload }
    }

    /** "EPUB, 545 KB" → 558080; "1,2 MB" → 1258291. -1 when the text gives no size. */
    fun sizeIn(text: String): Long {
        val m = SIZE.find(text) ?: return -1
        val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return -1
        val unit = when (m.groupValues[2].lowercase()) { "k" -> 1L shl 10; "m" -> 1L shl 20; "g" -> 1L shl 30; "t" -> 1L shl 40; else -> 1L }
        return (n * unit).toLong().takeIf { it > 0 } ?: -1
    }

    /** "Yesteryear | Some Author | Site name" → "Yesteryear": the part of a page title that names the thing. */
    fun titleForFile(pageTitle: String): String {
        val t = pageTitle.replace(SPACES, " ").trim()
        val first = t.split(" | ", " – ", " — ", " - ", " :: ", " · ", " « ", " » ").firstOrNull { it.trim().length >= 2 }?.trim()
        return (first ?: t).take(80)
    }

    /** A name until the server sends its own: the page's title (else the button's text) with the format. */
    fun fileNameFor(pageTitle: String?, label: String, format: String, index: Int = 0): String {
        fun clean(s: String) = s.replace(NOT_IN_NAMES, " ").replace(SPACES, " ").trim().take(60)
        val base = clean(titleForFile(pageTitle.orEmpty())).ifBlank { clean(label) }.ifBlank { "file" }
        return base + (if (index > 0) " $index" else "") + "." + format
    }
}
