package org.bridgecards.demo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import org.bridgecards.recognizer.Card
import org.bridgecards.recognizer.Rank
import org.bridgecards.recognizer.Suit

/**
 * One big rank and suit. The top third stays plain white: the card hangs over it, and it lights the card's face.
 * Suits are drawn as shapes so that they look the same on every phone.
 */
class CardView(context: Context) : View(context) {
    var card: Card? = null
        set(value) {
            field = value
            contentDescription = value?.let { resources.getString(R.string.card_spoken, rankName(it.rank), suitName(it.suit)) }
            invalidate()
        }
    var message: String = ""
        set(value) { if (field != value) { field = value; invalidate() } }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD) }
    private val note = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5B6168.toInt(); textAlign = Paint.Align.CENTER }
    private val box = Rect()

    init { setBackgroundColor(Color.WHITE); accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        note.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f, resources.displayMetrics)
        var y = h * .30f
        for (line in message.split('\n')) { canvas.drawText(line, w / 2, y, note); y += note.textSize * 1.35f }

        val c = card ?: return
        val color = if (c.suit.isRed) 0xFFC8102E.toInt() else 0xFF101418.toInt()
        // rank and suit side by side in the lower part of the screen
        val area = RectF(w * .06f, h * .42f, w * .94f, h * .92f)
        text.color = color; ink.color = color
        text.textSize = 200f
        text.getTextBounds(c.rank.label, 0, c.rank.label.length, box)
        val size = minOf(area.height() * .62f, area.width() / (box.width() / box.height().toFloat() + SUIT_SCALE + GAP))
        text.textSize = 200f * size / box.height()
        text.getTextBounds(c.rank.label, 0, c.rank.label.length, box)
        val total = box.width() + size * (GAP + SUIT_SCALE)
        val left = (w - total) / 2; val top = area.centerY() - size / 2
        canvas.drawText(c.rank.label, left - box.left, top - box.top, text)
        val s = size * SUIT_SCALE
        canvas.drawPath(suitPath(c.suit, RectF(left + total - s, area.centerY() - s / 2, left + total, area.centerY() + s / 2)), ink)
    }

    private fun suitPath(suit: Suit, r: RectF): Path {
        fun x(v: Float) = r.left + r.width() * v
        fun y(v: Float) = r.top + r.height() * v
        val p = Path()
        when (suit) {
            Suit.DIAMONDS -> { p.moveTo(x(.5f), y(0f)); p.lineTo(x(.9f), y(.5f)); p.lineTo(x(.5f), y(1f)); p.lineTo(x(.1f), y(.5f)); p.close() }
            Suit.HEARTS -> {
                p.moveTo(x(.5f), y(.98f))
                p.cubicTo(x(.36f), y(.76f), x(.02f), y(.58f), x(.02f), y(.29f)); p.cubicTo(x(.02f), y(-.02f), x(.42f), y(-.04f), x(.5f), y(.24f))
                p.cubicTo(x(.58f), y(-.04f), x(.98f), y(-.02f), x(.98f), y(.29f)); p.cubicTo(x(.98f), y(.58f), x(.64f), y(.76f), x(.5f), y(.98f)); p.close()
            }
            Suit.SPADES -> {
                p.moveTo(x(.5f), y(.0f))
                p.cubicTo(x(.62f), y(.22f), x(.97f), y(.4f), x(.97f), y(.62f)); p.cubicTo(x(.97f), y(.86f), x(.66f), y(.88f), x(.54f), y(.7f))
                p.cubicTo(x(.55f), y(.85f), x(.6f), y(.94f), x(.68f), y(1f)); p.lineTo(x(.32f), y(1f)); p.cubicTo(x(.4f), y(.94f), x(.45f), y(.85f), x(.46f), y(.7f))
                p.cubicTo(x(.34f), y(.88f), x(.03f), y(.86f), x(.03f), y(.62f)); p.cubicTo(x(.03f), y(.4f), x(.38f), y(.22f), x(.5f), y(0f)); p.close()
            }
            Suit.CLUBS -> {
                val q = r.width() * .235f
                for ((cx, cy) in listOf(.5f to .235f, .245f to .6f, .755f to .6f)) p.addCircle(x(cx), y(cy), q, Path.Direction.CW)
                p.addRect(x(.4f), y(.35f), x(.6f), y(.65f), Path.Direction.CW)
                p.moveTo(x(.46f), y(.55f)); p.lineTo(x(.54f), y(.55f)); p.cubicTo(x(.54f), y(.85f), x(.6f), y(.94f), x(.68f), y(1f)); p.lineTo(x(.32f), y(1f)); p.cubicTo(x(.4f), y(.94f), x(.46f), y(.85f), x(.46f), y(.55f)); p.close()
            }
        }
        return p
    }

    private fun rankName(r: Rank) = when (r) {
        Rank.ACE -> resources.getString(R.string.ace); Rank.JACK -> resources.getString(R.string.jack)
        Rank.QUEEN -> resources.getString(R.string.queen); Rank.KING -> resources.getString(R.string.king)
        else -> r.label
    }
    private fun suitName(s: Suit) = resources.getString(when (s) {
        Suit.CLUBS -> R.string.clubs; Suit.DIAMONDS -> R.string.diamonds; Suit.HEARTS -> R.string.hearts; Suit.SPADES -> R.string.spades
    })

    private companion object { const val SUIT_SCALE = .92f; const val GAP = .22f }
}
