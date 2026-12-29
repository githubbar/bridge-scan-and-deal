package com.leykin.cardscan

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import java.util.Random

/** Green card-table cloth: a fine weave, a little lighter in the middle where the lamp would be. */
class Cloth : Drawable() {
    private val weave = Paint()
    private val light = Paint()

    init { weave.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }

    override fun draw(canvas: Canvas) {
        val b = bounds; if (b.isEmpty) return
        canvas.drawRect(b, weave)
        light.shader = RadialGradient(b.exactCenterX(), b.top + b.height() * .42f, maxOf(b.width(), b.height()) * .72f,
            intArrayOf(Color.argb(46, 170, 230, 190), Color.argb(0, 0, 0, 0), Color.argb(120, 0, 20, 10)), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(b, light)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.OPAQUE

    private companion object {
        const val SIZE = 128
        val tile: Bitmap by lazy {
            val r = Random(7); val px = IntArray(SIZE * SIZE)
            val warp = IntArray(SIZE) { r.nextInt(9) - 4 }; val weft = IntArray(SIZE) { r.nextInt(9) - 4 }   // threads differ slightly
            for (y in 0 until SIZE) for (x in 0 until SIZE) {
                val over = if ((x / 2 + y / 2) % 2 == 0) 5 + warp[x] else -5 + weft[y]
                val v = over + r.nextInt(9) - 4
                px[y * SIZE + x] = Color.rgb((17 + v).coerceIn(0, 255), (99 + v).coerceIn(0, 255), (66 + v).coerceIn(0, 255))
            }
            Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888)
        }
    }
}

/** The middle of the table: the four sides, red when vulnerable, with a D beside the dealer. */
class Compass(context: Context, private val dealer: Seat?, private val vulnerable: String) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat(); val x = (width - s) / 2; val y = (height - s) / 2; val e = s * .24f
        fun side(seat: Seat, l: Float, t: Float, r: Float, b: Float) {
            val hot = vulnerable == "All" || vulnerable == (if (seat == Seat.N || seat == Seat.S) "NS" else "EW")
            p.color = if (hot) Look.RED else Color.WHITE
            canvas.drawRoundRect(x + l, y + t, x + r, y + b, s * .05f, s * .05f, p)
            p.color = if (hot) Color.WHITE else Look.INK; p.textAlign = Paint.Align.CENTER; p.textSize = s * .17f; p.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(seat.name, x + (l + r) / 2, y + (t + b) / 2 + s * .06f, p)
        }
        side(Seat.N, e, 0f, s - e, e - s * .02f); side(Seat.S, e, s - e + s * .02f, s - e, s)
        side(Seat.W, 0f, e, e - s * .02f, s - e); side(Seat.E, s - e + s * .02f, e, s, s - e)
        if (dealer != null) {
            val c = s / 2; val d = s * .13f
            val (cx, cy) = when (dealer) { Seat.N -> c to c - d; Seat.S -> c to c + d; Seat.W -> c - d to c; Seat.E -> c + d to c }
            p.color = Color.rgb(240, 196, 70); canvas.drawCircle(x + cx, y + cy, s * .1f, p)
            p.color = Look.INK; p.textSize = s * .13f; canvas.drawText("D", x + cx, y + cy + s * .045f, p)
        }
    }
}

/** One hand on a cream card. */
fun Activity.handPanel(name: String, hand: Map<Suit, String>, note: String): LinearLayout = column().apply {
    background = rounded(Look.CREAM, 12); setPadding(dp(11), dp(9), dp(9), dp(11))
    addView(LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(text(name, 15f, Look.INK, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); addView(text(note, 12f, Look.SOFT))
    }, full())
    for ((suit, ranks) in hand) {
        val line = SpannableStringBuilder(suit.symbol)
        line.setSpan(ForegroundColorSpan(Look.suit(suit)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        line.append("  ").append(if (ranks.isEmpty()) "–" else ranks.map { if (it == 'T') "10" else "$it" }.joinToString(" "))
        addView(text(line, 20f).apply {
            setSingleLine(); setAutoSizeTextTypeUniformWithConfiguration(10, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP); gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(31)))
    }
}

/** The usual bridge diagram: North on top, West and East at the sides, South below. */
fun Activity.table(dealer: Seat?, vulnerable: String, hand: (Seat) -> Map<Suit, String>, note: (Seat) -> String): LinearLayout {
    fun panel(s: Seat) = handPanel(s.word, hand(s), note(s))
    fun centred(s: Seat) = LinearLayout(this).apply { gravity = Gravity.CENTER_HORIZONTAL; addView(panel(s), LinearLayout.LayoutParams(dp(190), WRAP_CONTENT)) }
    return column().apply {
        addView(centred(Seat.N), full())
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(panel(Seat.W), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(Compass(context, dealer, vulnerable), LinearLayout.LayoutParams(dp(72), dp(72)).apply { leftMargin = dp(5); rightMargin = dp(5) })
            addView(panel(Seat.E), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }, below(10))
        addView(centred(Seat.S), below(10))
    }
}
