package com.leykin.cardscan

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.concurrent.thread

/** Home: from a file to the table, from the table to a file, and every board set kept so far. */
class MainActivity : ComponentActivity() {
    private lateinit var sets: LinearLayout

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) open(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val col = column()
        col.addView(text("Bridge Scan and Deal", 28f, bold = true), full())
        col.addView(text(suits(), 20f), below(2))

        val deal = panel()
        deal.addView(text("From a file to the table", 20f, bold = true))
        deal.addView(text("Open a PBN or LIN file, then deal its boards with any shuffled pack.", 15f, Look.SOFT), below(4))
        deal.addView(primary("Open a board file") { pick.launch(arrayOf("*/*")) }, below(14))
        col.addView(deal, below(18))

        val save = panel()
        save.addView(text("From the table to a file", 20f, bold = true))
        save.addView(text("Read real cards and keep them as boards, ready to save or share.", 15f, Look.SOFT), below(4))
        save.addView(row(primary("Scan hands") { startActivity(Intent(this, FanActivity::class.java)) },
            primary("Deal a pack") { startActivity(LiveActivity.record(this, "")) }), below(14))
        col.addView(save, below(14))

        col.addView(text("Your boards", 20f, bold = true), below(26))
        sets = column()
        col.addView(sets, below(6))
        col.addView(row(quiet("Try reading cards") { startActivity(LiveActivity.practice(this)) },
            quiet("Settings") { startActivity(Intent(this, SettingsActivity::class.java)) }), below(16))
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(col); padForSystemBars(dp(20)); clipToPadding = false })
        statusBarOn(false)
        if (savedInstanceState == null) openFrom(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); openFrom(intent) }

    override fun onResume() { super.onResume(); refresh() }

    private fun refresh() {
        sets.removeAllViews()
        val all = Library.of(this).list()
        if (all.isEmpty()) sets.addView(text("Files you open and boards you read from cards will appear here.", 15f, Look.SOFT), below(4))
        all.forEach { s -> sets.addView(line(s), below(10)) }
    }

    private fun line(s: BoardSet): View = panel().apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(13), dp(14), dp(13))
        val words = column()
        words.addView(text(s.name, 17f, bold = true).apply { maxLines = 2 }); words.addView(text(s.summary, 14f, Look.SOFT))
        addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); addView(text("›", 26f, Look.SOFT))
        setOnClickListener { startActivity(BoardsActivity.show(this@MainActivity, s.id)) }
    }

    /** A board file tapped in a file manager or mail, or shared from another app. */
    private fun openFrom(i: Intent) {
        @Suppress("DEPRECATION")
        val uri = when (i.action) { Intent.ACTION_VIEW -> i.data; Intent.ACTION_SEND -> i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri; else -> null }
        if (uri != null) open(uri)
        else if (i.action == Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { take(Library.of(this).import("Shared boards", it)) }
    }

    private fun open(uri: Uri) {
        thread {
            val done: () -> Unit = try {
                val bytes = (contentResolver.openInputStream(uri) ?: error("the file did not open")).use { s ->
                    val b = ByteArray(MAX + 1); var n = 0
                    while (n < b.size) { val k = s.read(b, n, b.size - n); if (k < 0) break; n += k }
                    require(n <= MAX) { "it is too large" }; b.copyOf(n)
                }
                val r = Library.of(this).import(nameOf(uri), String(bytes, Charsets.UTF_8)); { take(r) }
            } catch (e: Exception) { { tell("Could not open that file", "${e.message ?: "Unknown problem"}.") } }
            runOnUiThread { if (!isFinishing && !isDestroyed) done() }
        }
    }

    private fun nameOf(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { return it } }
        } catch (_: RuntimeException) {}
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Opened file"
    }

    private fun take(r: Library.Imported) {
        val s = r.set
        if (s == null) {
            tell("No boards found", if (r.format == "unknown") "This app reads PBN and LIN files. PDF hand records do not work."
                else "The file has no complete deal. ${r.problems.take(3).joinToString(". ")}")
            return
        }
        startActivity(BoardsActivity.show(this, s.id, r.problems.takeIf { it.isNotEmpty() }?.let { p ->
            "${p.size} board${if (p.size == 1) "" else "s"} could not be read: ${p.take(3).joinToString("; ")}" }))
    }

    private companion object { const val MAX = 5_000_000 }
}
