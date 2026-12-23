package app.cookies.browser.downloads

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException

/** Moves finished files into the shared Downloads/Cookies folder. No storage permission needed. */
object MediaStoreSaver {
    const val FOLDER = "Cookies"

    fun save(context: Context, src: File, displayName: String, mime: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Couldn't create the file in Downloads")
        try {
            // The kernel copies it (copy_file_range / sendfile): several times faster for a big file
            // than reading and writing it through the app, and the phone stays cooler doing it.
            val fast = runCatching {
                resolver.openFileDescriptor(uri, "w")!!.use { pfd ->
                    java.io.FileOutputStream(pfd.fileDescriptor).channel.use { out -> copyAll(src, out) }
                }
            }.isSuccess
            if (!fast) resolver.openOutputStream(uri, "wt")!!.use { out -> src.inputStream().use { it.copyTo(out, 1 shl 18) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw if (e is IOException) e else IOException("Couldn't save the file", e)
        }
        src.delete()
        return uri
    }

    /** Appends all of [src] to [out] (at its current position), letting the kernel move the bytes. */
    fun copyAll(src: File, out: java.nio.channels.FileChannel) {
        java.io.FileInputStream(src).channel.use { input ->
            val size = input.size()
            var pos = 0L
            while (pos < size) {
                val n = input.transferTo(pos, size - pos, out)
                if (n <= 0) throw IOException("Copy stopped at $pos of $size bytes")
                pos += n
            }
        }
    }

    /** Copies [input] into Downloads/Cookies under [displayName] (for files that aren't downloads, like statuses). */
    fun saveStream(context: Context, input: java.io.InputStream, displayName: String, mime: String): Uri {
        val tmp = File.createTempFile("save", null, context.cacheDir)
        input.use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 18) } }
        return save(context, tmp, displayName, mime)
    }

    fun delete(context: Context, uri: String) {
        runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
    }

    fun mimeFor(fileName: String, serverMime: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val fromExt = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return when {
            serverMime != null && serverMime != "application/octet-stream" && serverMime.contains('/') &&
                !serverMime.startsWith("text/html") -> serverMime
            fromExt != null -> fromExt
            else -> "application/octet-stream"
        }
    }
}
