package com.leykin.cardscan

import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opens "Show the hands" and checks that no card is cut off, for suits of 0 to 13 cards and for large text. */
@RunWith(AndroidJUnit4::class)
class HandsFitTest {
    private val tools = InstrumentationRegistry.getInstrumentation()
    private val app = tools.targetContext

    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(tools.uiAutomation.executeShellCommand(c)).use { it.readBytes() }
    @After fun normalText() { shell("settings put system font_scale 1.0") }

    /** What is wrong with the way [v] shows its text, or null. */
    private fun problem(v: TextView): String? {
        val l = v.layout ?: return "\"${v.text}\" is not laid out"
        val room = v.width - v.compoundPaddingLeft - v.compoundPaddingRight
        val tall = v.height - v.compoundPaddingTop - v.compoundPaddingBottom
        val wide = (0 until l.lineCount).maxOf { l.getLineRight(it) }
        val split = Regex("10").findAll(v.text).any { l.getLineForOffset(it.range.first) != l.getLineForOffset(it.range.last) }
        return when {
            wide > room + 1 -> "\"${v.text}\" is $wide wide in $room"
            l.height > tall + 1 -> "\"${v.text}\" is ${l.height} high in $tall"
            l.getLineEnd(l.lineCount - 1) < v.text.length || (0 until l.lineCount).any { l.getEllipsisCount(it) > 0 } -> "\"${v.text}\" is cut short"
            split -> "\"${v.text}\" splits a 10"
            else -> null
        }
    }
    private fun texts(v: View): List<TextView> = if (v is ViewGroup) (0 until v.childCount).flatMap { texts(v.getChildAt(it)) } else listOfNotNull(v as? TextView)

    /** Seat [k] gets [n] cards of suit k; the rest is filled up so that every seat has 13. */
    private fun board(n: Int): Board {
        val plan = LinkedHashMap<Card, Seat>(); val seats = Seat.entries; val rest = ArrayList<Card>()
        Suit.entries.forEachIndexed { k, s -> Card.DECK.filter { it.suit == s }.forEachIndexed { i, c -> if (i < n) plan[c] = seats[k] else rest += c } }
        for (c in rest) plan[c] = seats.minByOrNull { s -> plan.values.count { it == s } }!!
        return Board("$n", Seat.N, "None", plan)
    }

    @Test fun everyCardShows() {
        val library = Library.of(app); val set = library.create("Long suits", (4..13).map(::board)); val wrong = ArrayList<String>()
        for (scale in listOf("1.0", "1.3", "2.0")) {
            shell("settings put system font_scale $scale"); Thread.sleep(1500)
            for (i in set.boards.indices) ActivityScenario.launch<HandsActivity>(HandsActivity.show(app, set.id, i)).use { a ->
                tools.waitForIdleSync()
                a.onActivity { act ->
                    assertEquals(scale.toFloat(), act.resources.configuration.fontScale, .01f)
                    val lines = texts(act.window.decorView); val suits = lines.filterIsInstance<SuitLine>()
                    assertEquals(16, suits.size); assertEquals(52, suits.sumOf { v -> Regex("10|[AKQJ2-9]").findAll(v.text).count() })
                    lines.mapNotNull(::problem).forEach { wrong += "Text size $scale, board ${set.boards[i].number}: $it" }
                }
            }
        }
        library.delete(set.id); assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** The way version 1.1 showed a suit, to prove that the check above notices a cut-off card. */
    @Test fun theCheckNoticesACutOffCard() {
        val set = Library.of(app).create("One", listOf(board(5)))
        ActivityScenario.launch<HandsActivity>(HandsActivity.show(app, set.id, 0)).use { a ->
            a.onActivity { act ->
                val v = act.text("♥  Q 9 7 4 2", 20f).apply { setSingleLine(); setAutoSizeTextTypeUniformWithConfiguration(10, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP) }
                v.measure(View.MeasureSpec.makeMeasureSpec(act.dp(90), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(act.dp(31), View.MeasureSpec.EXACTLY))
                v.layout(0, 0, v.measuredWidth, v.measuredHeight); assertTrue("${problem(v)}", problem(v)?.contains("wide") == true)
            }
        }
        Library.of(app).delete(set.id)
    }
}
