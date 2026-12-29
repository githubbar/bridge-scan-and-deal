package com.leykin.cardscan

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import java.io.File

/**
 * Four hands on green cloth. Either a board of a set, or an unfinished reading whose last cards are entered by hand and which
 * then becomes a board.
 */
class HandsActivity : ComponentActivity() {
    private val library by lazy { Library.of(this) }
    private val setId by lazy { intent.getStringExtra(SET) ?: "" }
    private val index by lazy { intent.getIntExtra(BOARD, -1) }
    private var draft: HandLog? = null
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (index < 0) draft = try { HandLog.load(draftDir(this)) } catch (_: Exception) { finish(); return }
        scroll = ScrollView(this).apply { background = Cloth(); isFillViewport = true; clipToPadding = false }
        scroll.padForSystemBars(dp(14), dp(8), dp(16)); setContentView(scroll); statusBarOn(true); draw()
    }

    private fun draw() { scroll.removeAllViews(); scroll.addView(draft?.let(::unfinished) ?: board() ?: return finish()) }

    private fun note(s: String) = text(s, 15f, CHALK).apply { gravity = Gravity.CENTER }

    private fun board(): LinearLayout? {
        val set = library.load(setId); val b = set?.boards?.getOrNull(index) ?: return null
        val col = column()
        col.addView(topBar(b.title, Color.WHITE), full())
        col.addView(note("${b.dealerWords}. ${b.vulnerableWords}."), below(2))
        col.addView(android.widget.Space(this), LinearLayout.LayoutParams(1, dp(14), 1f))
        col.addView(table(b.dealer, b.vulnerable, b::hand) { "${b.points(it)} HCP" }, full())
        col.addView(android.widget.Space(this), LinearLayout.LayoutParams(1, dp(16), 1f))
        col.addView(row(secondary("Swap two cards") { swap(set, b) }, secondary("Deal it") { startActivity(LiveActivity.fromFile(this, setId, index)) }), full())
        return col
    }

    /** Corrects a misread or misdealt board: both cards change hands, so every seat keeps 13. */
    private fun swap(set: BoardSet, b: Board) = card("First card", b) { x -> card("Swap ${x.label} with", b, b.plan.getValue(x)) { y ->
        val plan = LinkedHashMap(b.plan); plan[x] = b.plan.getValue(y); plan[y] = b.plan.getValue(x)
        set.boards[index] = b.copy(plan = plan); library.save(set); draw()
    } }

    private fun card(title: String, b: Board, not: Seat? = null, use: (Card) -> Unit) {
        val seats = Seat.entries.filter { it != not }
        choose("$title: whose card?", seats.map { it.word }) { i ->
            val cards = Card.DECK.filter { b.plan[it] == seats[i] }
            choose("$title, from ${seats[i].word}", cards.map { it.label }) { use(cards[it]) }
        }
    }

    private fun unfinished(log: HandLog): LinearLayout {
        val col = column(); val miss = log.missing
        col.addView(topBar(if (log.complete) "All 52 cards" else "${log.cards.size} of 52 cards", Color.WHITE), full())
        val words = when {
            log.complete -> "Check the hands, then save them."
            miss.isEmpty() -> "Every seat needs 13 cards. Remove a card and add it to the right seat."
            miss.size <= 8 -> "Missing: ${miss.joinToString("  ") { it.label }}." + if (log.plan == null) " If one was skipped, later cards are in the wrong seat until you add it in its place." else ""
            else -> "${miss.size} cards have no seat yet."
        }
        col.addView(note(words), below(2))
        col.addView(android.widget.Space(this), LinearLayout.LayoutParams(1, dp(14), 1f))
        col.addView(table(null, "None", log::hand) { "${log.count(it)} cards" }, full())
        col.addView(android.widget.Space(this), LinearLayout.LayoutParams(1, dp(16), 1f))
        if (log.complete) col.addView(secondary("Save as a board") { save(log) }, full())
        val add = secondary("Add a card") { add(log) }; val remove = secondary("Remove a card") { remove(log) }
        if (miss.isEmpty()) col.addView(remove, below(10)) else col.addView(if (log.cards.isEmpty()) add else row(add, remove), full())
        return col
    }

    private fun save(log: HandLog) {
        val (set, at) = library.add(setId, log); draftDir(this).deleteRecursively()
        startActivity(BoardsActivity.show(this, set.id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish()
        android.widget.Toast.makeText(this, "Saved as ${set.boards[at].title}.", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun changed(log: HandLog) { log.save(draftDir(this)); draw() }

    private fun add(log: HandLog) {
        val miss = log.missing; val plan = log.plan
        choose("Which card?", miss.map { it.label }) { k ->
            val c = miss[k]
            if (plan != null) choose("Who has ${c.label}?", Seat.entries.map { "${it.word}, ${log.count(it)} cards" }) { s -> plan[c] = Seat.entries[s]; log.cards += c; changed(log) }
            else choose("Where was ${c.label} dealt?", listOf("First") + log.cards.mapIndexed { i, x -> "After ${i + 1}. ${x.label}" }) { log.cards.add(it, c); changed(log) }
        }
    }

    private fun remove(log: HandLog) = choose("Remove which card?", log.cards.mapIndexed { i, c -> "${c.label}, ${log.seatOf(i).word}" }) { i ->
        log.plan?.remove(log.cards[i]); log.cards.removeAt(i); changed(log)
    }

    companion object {
        private const val SET = "set"
        private const val BOARD = "board"
        private val CHALK = Color.rgb(226, 240, 232)
        private fun draftDir(c: Context) = File(c.filesDir, "draft").apply { mkdirs() }
        fun show(c: Context, set: String, board: Int): Intent = Intent(c, HandsActivity::class.java).putExtra(SET, set).putExtra(BOARD, board)
        /** Opens an unfinished reading for correction; it is saved to [set] once complete. */
        fun fix(c: Context, log: HandLog, set: String): Intent {
            draftDir(c).deleteRecursively(); log.save(draftDir(c))
            return Intent(c, HandsActivity::class.java).putExtra(SET, set)
        }
    }
}
