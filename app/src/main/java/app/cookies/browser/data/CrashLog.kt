package app.cookies.browser.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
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
                    append(head(versionName, "crashed", System.currentTimeMillis()))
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

    private fun head(versionName: String, what: String, at: Long) =
        "Cookies $versionName $what on ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(at))}\n" +
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n"

    private var noted = ""

    /**
     * How much is open, only as numbers, for when Android closes Cookies (see [closedByPhone]). Kept here: Android has a place for
     * it beside the reason, but the web engine writes notes of its own there, over the ones of the app.
     */
    fun note(context: Context, tabs: Int, awake: Int) {
        val now = "$tabs tabs, $awake pages awake"
        if (Build.VERSION.SDK_INT < 30 || now == noted) return
        noted = now
        runCatching { notes(context).edit().putString("open", now).apply() }
    }

    private fun notes(context: Context) = context.getSharedPreferences("crash_log", Context.MODE_PRIVATE)

    /**
     * Not every end is a crash that Cookies can note down itself: without memory left, Android closes an app from one moment to
     * the next, and a fault in the web engine takes the app along. Android remembers why. Told once, and only if you
     * were using Cookies when it happened.
     */
    fun closedByPhone(context: Context, versionName: String): String? {
        if (Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            val last = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(context.packageName, 0, 8)
                .filter { it.processName == context.packageName }.maxByOrNull { it.timestamp } ?: return null
            val told = notes(context)
            // Nothing from before this version was installed.
            val since = maxOf(told.getLong("told", 0L), context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime)
            if (last.timestamp <= since) return null
            told.edit().putLong("told", last.timestamp).commit()
            if (last.importance != ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return null
            val why = when (last.reason) {
                ApplicationExitInfo.REASON_LOW_MEMORY -> "The phone ran out of memory"
                // How phones that don't tell the two apart report the same.
                ApplicationExitInfo.REASON_SIGNALED -> if (last.status == 9 && !ActivityManager.isLowMemoryKillReportSupported()) "The phone stopped it, most likely for its memory" else return null
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "A fault in the web engine or another part below the app (signal ${last.status})"
                ApplicationExitInfo.REASON_ANR -> "Cookies didn\u2019t answer in time"
                else -> return null
            }
            buildString {
                append(head(versionName, "was closed by the phone", last.timestamp))
                append("Reason: ").append(why).append('\n')
                told.getString("open", null)?.let { append("Open: ").append(it).append('\n') }
                append("Memory in use: ").append(maxOf(last.rss, last.pss) / 1024).append(" MB\n")
                last.description?.takeIf { it.isNotBlank() }?.let { append("Android says: ").append(it.take(300)).append('\n') }
                runCatching { android.webkit.WebView.getCurrentWebViewPackage() }.getOrNull()?.let { append("Web engine: ").append(it.packageName).append(' ').append(it.versionName).append('\n') }
                // Where in the engine it was: without that, a fault there can only be guessed at.
                if (last.reason == ApplicationExitInfo.REASON_CRASH_NATIVE && Build.VERSION.SDK_INT >= 31) runCatching {
                    last.traceInputStream?.use { Tombstone.read(it.readBytes()) }?.let { append('\n').append(it) }
                }
                // What the app's own threads were doing.
                if (last.reason == ApplicationExitInfo.REASON_ANR) runCatching {
                    last.traceInputStream?.bufferedReader()?.use { it.readText() }?.let { t -> append('\n').append(t.drop(t.indexOf("\"main\"").coerceAtLeast(0)).take(12_000)) }
                }
            }
        }.getOrNull()
    }

    fun isGlassCrash(trace: String): Boolean =
        trace.contains("com.kyant.backdrop") || trace.contains("RuntimeShader") || trace.contains("RenderEffect") ||
            trace.contains(".browser.ui.GlassKt")
}
