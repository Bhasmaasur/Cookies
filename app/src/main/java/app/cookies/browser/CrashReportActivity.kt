package app.cookies.browser

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Shows what made Cookies crash last time, so it can be copied or shared, then opens Cookies again. */
class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val body = TextView(this).apply {
            this.text = text
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        var reopen = true
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setIcon(R.drawable.cookies_app_icon)
            .setTitle("Cookies closed unexpectedly")
            .setMessage("Here's what went wrong last time. Copy or share it so it can be fixed. Nothing is sent unless you share it.")
            .setView(ScrollView(this).apply { addView(body) })
            .setPositiveButton("Share") { _, _ ->
                reopen = false
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Cookies crash report").putExtra(Intent.EXTRA_TEXT, text)
                runCatching { startActivity(Intent.createChooser(send, "Share crash report")) }
            }
            .setNegativeButton("Copy") { _, _ ->
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Cookies crash report", text))
                Toast.makeText(this, "Crash report copied", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Open Cookies", null)
            .setOnDismissListener {
                if (reopen) startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            .show()
    }

    companion object {
        const val EXTRA_TEXT = "text"
    }
}
