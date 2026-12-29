package com.leykin.cardscan

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

/** One set of boards: deal them, add to them, and save or share them as a file. The list never shows the cards. */
class BoardsActivity : ComponentActivity() {
    private val library by lazy { Library.of(this) }
    private lateinit var set: BoardSet
    private lateinit var top: LinearLayout
    private lateinit var head: LinearLayout
    private val rows = Rows()

    private val saveAs = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> if (uri != null) writeTo(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        set = library.load(intent.getStringExtra(SET) ?: "") ?: run { finish(); return }
        top = column(); head = column()
        val list = ListView(this).apply {
            divider = null; clipToPadding = false; addHeaderView(head, null, false); adapter = rows
            setOnItemClickListener { _, _, i, _ -> if (i in 1..set.boards.size) menu(i - 1) }
        }
        val col = column()
        col.addView(top, full()); col.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        col.padForSystemBars(dp(20), dp(8), 0); setContentView(col); statusBarOn(false)
        if (savedInstanceState == null) intent.getStringExtra(NOTE)?.let { tell("Some boards were skipped", it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        library.load(intent.getStringExtra(SET) ?: "")?.let { set = it }
    }

    override fun onResume() {
        super.onResume()
        set = library.load(set.id) ?: run { finish(); return }
        draw()
    }

    private fun draw() {
        top.removeAllViews(); head.removeAllViews()
        top.addView(topBar(set.name, more = "Edit" to ::edit), full())
        head.addView(text(set.summary, 15f, Look.SOFT), below(2))
        val next = set.nextToDeal()
        if (next != null) head.addView(primary("Deal Board ${set.boards[next].number}") { startActivity(LiveActivity.fromFile(this, set.id, next)) }, below(14))
        else if (set.boards.isNotEmpty()) head.addView(primary("Deal them all again") { set.boards.forEach { it.dealt = false }; keep() }, below(14))
        if (set.boards.isNotEmpty()) head.addView(row(secondary("Share file", ::share), secondary("Save file") { saveAs.launch(Library.fileName(set)) }), below(10))
        head.addView(quiet("Add a board from real cards", ::add), below(4))
        head.addView(View(this), LinearLayout.LayoutParams(1, dp(6)))
        rows.notifyDataSetChanged()
    }

    private fun keep() { library.save(set); draw() }

    private fun menu(i: Int) {
        val b = set.boards[i]
        choose(b.title, listOf("Deal this board", "Show the hands", if (b.dealt) "Mark as not dealt" else "Mark as dealt", "Change its number", "Delete it")) { k ->
            when (k) {
                0 -> startActivity(LiveActivity.fromFile(this, set.id, i))
                1 -> startActivity(HandsActivity.show(this, set.id, i))
                2 -> { b.dealt = !b.dealt; keep() }
                3 -> ask("Board number", b.number, true) { s ->
                    val n = s.toInt()
                    set.boards[i] = b.copy(number = "$n", dealer = BoardFile.dealerOf(n), vulnerable = BoardFile.vulnerableOf(n)); keep()
                }
                else -> confirm("Delete ${b.title}?", "Its cards are removed from this set.", "Delete") { set.boards.removeAt(i); keep() }
            }
        }
    }

    private fun edit() = choose(set.name, listOf("Rename", if (set.dealtCount > 0) "Mark all as not dealt" else "Mark all as dealt", "Delete these boards")) { k ->
        when (k) {
            0 -> ask("Name", set.name, false) { set.name = it; keep() }
            1 -> { val to = set.dealtCount == 0; set.boards.forEach { it.dealt = to }; keep() }
            else -> confirm("Delete \"${set.name}\"?", "The boards are removed from this app. Files you saved or shared stay where they are.", "Delete") { library.delete(set.id); finish() }
        }
    }

    private fun add() = choose("Add a board", listOf("Scan the four hands", "Deal a shuffled pack")) { k ->
        startActivity(if (k == 0) FanActivity.into(this, set.id) else LiveActivity.record(this, set.id))
    }

    private fun ask(title: String, now: String, number: Boolean, use: (String) -> Unit) {
        val field = EditText(this).apply {
            setText(now); setSelection(text.length); setSingleLine(); textSize = 18f
            inputType = if (number) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        val box = FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(field) }
        android.app.AlertDialog.Builder(this).setTitle(title).setView(box).setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
            val s = field.text.toString().trim()
            if (s.isNotEmpty() && (!number || (s.toIntOrNull() ?: 0) in 1..9999)) use(s) else Toast.makeText(this, "Not changed.", Toast.LENGTH_SHORT).show()
        }.show()
    }

    private fun content() = BoardFile.write(set.name, Library.today("yyyy.MM.dd"), set.boards)

    private fun writeTo(uri: Uri) {
        val said = try {
            (contentResolver.openOutputStream(uri, "wt") ?: error("the file did not open")).use { it.write(content().toByteArray()) }
            "Saved ${set.boards.size} board${if (set.boards.size == 1) "" else "s"}."
        } catch (e: Exception) { "Could not save: ${e.message}" }
        Toast.makeText(this, said, Toast.LENGTH_LONG).show()
    }

    private fun share() {
        try {
            val dir = File(cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
            val f = File(dir, Library.fileName(set)).apply { writeText(content()) }
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            val send = Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, set.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(f.name, uri)
            startActivity(Intent.createChooser(send, "Share ${f.name}"))
        } catch (e: Exception) { tell("Could not share", "${e.message}") }
    }

    private inner class Rows : BaseAdapter() {
        override fun getCount() = set.boards.size
        override fun getItem(i: Int) = set.boards[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val c = this@BoardsActivity; val b = set.boards[i]
            val line = old as? LinearLayout ?: LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(9), dp(4), dp(9))
                addView(text("", 18f, Look.GREEN, true).apply { gravity = Gravity.CENTER; background = rounded(Look.TINT, 12) }, LinearLayout.LayoutParams(dp(48), dp(48)))
                addView(column().apply { addView(text("", 16f)); addView(text("", 14f, Look.SOFT)) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = dp(14) })
                addView(text("", 14f, Look.GREEN, true))
                layoutParams = AbsListView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            }
            (line.getChildAt(0) as TextView).text = b.number
            val words = line.getChildAt(1) as LinearLayout
            (words.getChildAt(0) as TextView).text = b.dealerWords; (words.getChildAt(1) as TextView).text = b.vulnerableWords
            (line.getChildAt(2) as TextView).text = if (b.dealt) "✓ Dealt" else ""
            return line
        }
    }

    companion object {
        private const val SET = "set"
        private const val NOTE = "note"
        fun show(c: Context, id: String, note: String? = null): Intent = Intent(c, BoardsActivity::class.java).putExtra(SET, id).putExtra(NOTE, note)
    }
}
