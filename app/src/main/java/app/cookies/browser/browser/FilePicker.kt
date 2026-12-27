package app.cookies.browser.browser

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap

/**
 * Choosing files for a page to upload.
 *
 * WebView can write the request for a file picker and read its answer itself, but it only ever reads one file back: picking two
 * gave the page nothing at all. And of a page's list of endings it knows just a few.
 */
object FilePicker {
    /** What to ask the phone for. [accepts] is the page's list: types ("image/png") and endings (".zip"). */
    fun request(accepts: Array<String>?, several: Boolean): Intent {
        val types = typesFor(accepts)
        // For pictures and videos alone, Android 13 and later answer with their photo picker. The date of its files changes from
        // one look to the next, and WebView then stops the upload ("the file changed"). The files app has the same pictures.
        val onlyMedia = types.isNotEmpty() && types.all { it.startsWith("image/") || it.startsWith("video/") }
        return Intent(if (onlyMedia) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(types.singleOrNull() ?: "*/*")
            .apply { if (types.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray()) }
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, several)
    }

    /** The types to show, or none for every file. An ending this phone doesn't know can't be asked for: then all files show. */
    internal fun typesFor(accepts: Array<String>?): List<String> {
        val wanted = accepts.orEmpty().flatMap { it.split(',', ';') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val types = wanted.map { w ->
            when {
                w == "*/*" || w == "*" -> return emptyList()
                w.startsWith(".") -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(w.drop(1)) ?: return emptyList()
                TYPE.matches(w) -> w
                else -> return emptyList()
            }
        }
        return types.distinct()
    }

    /** Every file that was picked, in the order they come in. Null: none. */
    fun answer(resultCode: Int, data: Intent?): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK || data == null) return null
        val clip = data.clipData
        val many = if (clip == null) emptyList() else (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
        return many.ifEmpty { listOfNotNull(data.data) }.distinct().takeIf { it.isNotEmpty() }?.toTypedArray()
    }

    private val TYPE = Regex("[a-z0-9.+-]+/([a-z0-9.+_-]+|\\*)")
}
