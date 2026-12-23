package app.cookies.browser.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import java.io.File
import kotlin.math.max

/**
 * The home page background photo the person picked from their gallery. A downsized copy is
 * kept in the app's own storage (the original is never changed), and colours are taken from it
 * so the rest of the app can match.
 */
object HomePhoto {
    private const val MAX_SIDE = 1600

    class Colors(val accent: Int, val tint: Int)

    fun file(context: Context) = File(context.filesDir, "home_photo.jpg")

    fun load(context: Context): Bitmap? = file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

    /** Copies the picked picture in and works out its colours. Runs on a background thread. */
    fun import(context: Context, uri: Uri): Colors {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width; val h = info.size.height
            val scale = MAX_SIDE.toFloat() / max(w, h)
            if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val tmp = File(context.filesDir, "home_photo.tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        if (!tmp.renameTo(file(context))) { tmp.copyTo(file(context), overwrite = true); tmp.delete() }
        return colorsOf(bmp)
    }

    fun remove(context: Context) { file(context).delete() }

    fun colorsOf(bmp: Bitmap): Colors {
        val p = Palette.from(bmp).maximumColorCount(16).generate()
        val dominant = p.dominantSwatch?.rgb ?: 0xFFD97757.toInt()
        val lively = p.vibrantSwatch?.rgb ?: p.darkVibrantSwatch?.rgb ?: p.lightVibrantSwatch?.rgb ?: p.mutedSwatch?.rgb ?: dominant
        return Colors(usableAccent(lively), dominant)
    }

    /**
     * Keeps a colour taken from a photo usable as the accent: rich enough to stand out, and dark
     * enough for white text and icons on it to read.
     */
    fun usableAccent(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        if (hsl[1] > 0.08f) hsl[1] = hsl[1].coerceIn(0.35f, 0.75f)
        hsl[2] = hsl[2].coerceIn(0.36f, 0.52f)
        return ColorUtils.HSLToColor(hsl)
    }
}
