package app.cookies.browser.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crash on the phone (nothing is sent anywhere), so Cookies can show it on the
 * next launch for you to copy or share. A crash inside the glass drawing also turns glass off,
 * so the app opens normally next time.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(context: Context, versionName: String) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val glassOff = isGlassCrash(trace)
                if (glassOff) {
                    // commit(), not apply(): the process is about to end.
                    app.getSharedPreferences(Settings.FILE, Context.MODE_PRIVATE).edit()
                        .putBoolean("liquid_glass_v3", false).commit()
                }
                val text = buildString {
                    append("Cookies ").append(versionName).append(" crashed on ")
                    append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())).append('\n')
                    append("Phone: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                    append(", Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
                    append("Thread: ").append(thread.name).append('\n')
                    if (glassOff) append("Liquid glass was turned off because the crash came from it.\n")
                    append('\n').append(trace.take(16_000))
                }
                File(app.filesDir, FILE).writeText(text)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The saved report, once: reading it removes it. */
    fun take(context: Context): String? {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return null
        return runCatching { f.readText() }.getOrNull().also { f.delete() }?.takeIf { it.isNotBlank() }
    }

    fun isGlassCrash(trace: String): Boolean =
        trace.contains("com.kyant.backdrop") || trace.contains("RuntimeShader") || trace.contains("RenderEffect") ||
            trace.contains(".browser.ui.GlassKt")
}
