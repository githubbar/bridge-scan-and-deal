package com.leykin.cardscan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Where a seat is, as seen by the dealer sitting at the bottom edge of the phone. */
enum class Direction(val degrees: Float, val words: String) {
    YOU(180f, "to yourself"), LEFT(270f, "to your left"), ACROSS(0f, "across the table"), RIGHT(90f, "to your right");
    companion object { fun of(seat: Seat, dealer: Seat) = entries[Math.floorMod(seat.ordinal - dealer.ordinal, 4)] }
}

/**
 * Draws the arrow against the edge of the screen that the card goes to. The dealing screen has two of these, above and below
 * the seat name; each one draws only the [places] given to it.
 */
class ArrowView(context: Context, private vararg val places: Direction) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var direction: Direction? = null
    private var color = GREEN

    /** Blinks on every call, so two cards in a row to the same seat still look like two cards. */
    fun show(d: Direction?, muted: Boolean = false) {
        direction = d?.takeIf { it in places }; color = if (muted) Color.rgb(170, 178, 175) else GREEN
        contentDescription = direction?.words; animate().cancel()
        alpha = if (direction == null) 1f else .15f
        invalidate(); if (direction != null) animate().alpha(1f).setDuration(140).start()
    }

    override fun onDraw(canvas: Canvas) {
        val d = direction ?: return
        val w = width.toFloat(); val h = height.toFloat(); paint.color = color
        val s = minOf(w, h, MAX_DP * resources.displayMetrics.density); val tip = s * .48f
        val x = when (d) { Direction.LEFT -> tip; Direction.RIGHT -> w - tip; else -> w / 2 }
        val y = when (d) { Direction.ACROSS -> tip; else -> h - tip }
        canvas.save(); canvas.translate(x, y); canvas.rotate(d.degrees); canvas.scale(s, s)
        path.rewind() // points up, unit square centred on zero
        path.moveTo(0f, -.48f); path.lineTo(.42f, -.02f); path.lineTo(.17f, -.02f); path.lineTo(.17f, .46f)
        path.lineTo(-.17f, .46f); path.lineTo(-.17f, -.02f); path.lineTo(-.42f, -.02f); path.close()
        canvas.drawPath(path, paint); canvas.restore()
    }

    private companion object { val GREEN = Look.GREEN; const val MAX_DP = 220f }
}
