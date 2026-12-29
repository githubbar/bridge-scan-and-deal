package com.leykin.cardscan

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Colors and building blocks shared by every screen. */
object Look {
    val INK = Color.rgb(24, 30, 27)
    val SOFT = Color.rgb(92, 102, 97)
    val LINE = Color.rgb(217, 225, 221)
    val GREEN = Color.rgb(14, 96, 66)
    val TINT = Color.rgb(233, 243, 238)
    val RED = Color.rgb(196, 30, 42)
    val AMBER = Color.rgb(150, 90, 0)
    val CREAM = Color.rgb(253, 252, 247)
    val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun suit(s: Suit) = if (s == Suit.HEARTS || s == Suit.DIAMONDS) RED else INK
}

fun Activity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Activity.text(s: CharSequence, size: Float = 16f, color: Int = Look.INK, bold: Boolean = false) = TextView(this).apply {
    text = s; textSize = size; setTextColor(color); if (bold) typeface = Look.MEDIUM; setLineSpacing(0f, 1.1f)
}

fun Activity.rounded(fill: Int, radius: Int, line: Int = 0) = GradientDrawable().apply {
    setColor(fill); setCornerRadius(dp(radius).toFloat()); if (line != 0) setStroke(maxOf(1, dp(1)), line)
}

/** [base] with a touch effect in [touch]. */
private fun pressable(base: Drawable, touch: Int) = RippleDrawable(ColorStateList.valueOf(touch), base, null)

private fun Activity.styled(s: String, textColor: Int, background: Drawable, onClick: () -> Unit) = Button(this).apply {
    text = s; isAllCaps = false; textSize = 17f; typeface = Look.MEDIUM; setTextColor(textColor); stateListAnimator = null
    minHeight = dp(54); minimumHeight = dp(54); setPadding(dp(14), dp(8), dp(14), dp(8)); this.background = background
    setOnClickListener { onClick() }
}

/** The one main action of a screen. */
fun Activity.primary(s: String, onClick: () -> Unit) =
    styled(s, Color.WHITE, pressable(rounded(Look.GREEN, 14), Color.argb(70, 255, 255, 255)), onClick)

fun Activity.secondary(s: String, onClick: () -> Unit) =
    styled(s, Look.GREEN, pressable(rounded(Color.WHITE, 14, Look.LINE), Color.argb(40, 14, 96, 66)), onClick)

fun Activity.quiet(s: String, onClick: () -> Unit) =
    styled(s, Look.GREEN, pressable(rounded(Color.WHITE, 14), Color.argb(40, 14, 96, 66)), onClick)

/** A button whose label shows a choice; each tap moves to the next one. */
fun Activity.choice(label: () -> String, change: () -> Unit): TextView {
    lateinit var b: TextView
    b = secondary(label()) { change(); b.text = label() }.apply { textSize = 15f }
    return b
}

/** Works only when held: hands and cards brush the screen while dealing. */
fun Activity.hold(s: String, action: () -> Unit) =
    secondary(s) {}.apply { textSize = 15f; setOnLongClickListener { action(); true } }

fun Activity.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Activity.row(vararg views: View, gap: Int = 10) = LinearLayout(this).apply {
    views.forEachIndexed { i, v -> addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = dp(gap) }) }
}

fun full() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
fun Activity.below(top: Int) = full().apply { topMargin = dp(top) }

/** A white panel with a thin edge. */
fun Activity.panel() = column().apply { background = rounded(Color.WHITE, 20, Look.LINE); setPadding(dp(18), dp(16), dp(18), dp(18)) }

/** Screen title with a way back. [more] is an optional second action on the right. */
fun Activity.topBar(title: String, color: Int = Look.INK, more: Pair<String, () -> Unit>? = null) = LinearLayout(this).apply {
    gravity = Gravity.CENTER_VERTICAL
    fun flat(s: String, size: Float, words: String, act: () -> Unit) = text(s, size, color, true).apply {
        gravity = Gravity.CENTER; contentDescription = words; minWidth = dp(48); minHeight = dp(48)
        background = pressable(rounded(Color.TRANSPARENT, 24), Color.argb(50, 128, 128, 128)); setOnClickListener { act() }
    }
    addView(flat("‹", 32f, "Back") { finish() }, LinearLayout.LayoutParams(dp(48), WRAP_CONTENT).apply { leftMargin = -dp(16) })
    addView(text(title, 22f, color, true).apply { maxLines = 2 }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
    if (more != null) addView(flat(more.first, 16f, more.first, more.second).apply { setPadding(dp(12), 0, dp(12), 0) }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
}

/** "♠♥♦♣" in their colors. */
fun suits(): CharSequence = SpannableStringBuilder().apply {
    for (s in Suit.entries) { val at = length; append(s.symbol); setSpan(ForegroundColorSpan(Look.suit(s)), at, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); append(' ') }
}

fun Activity.choose(title: String, items: List<String>, use: (Int) -> Unit) {
    AlertDialog.Builder(this).setTitle(title).setItems(items.toTypedArray()) { _, i -> use(i) }.show()
}

fun Activity.tell(title: String, message: String) {
    AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show()
}

fun Activity.confirm(title: String, message: String, yes: String, no: String = "Cancel", act: () -> Unit) {
    AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton(yes) { _, _ -> act() }.setNegativeButton(no, null).show()
}

/** Dark icons on white screens, light ones on the cloth. */
fun Activity.statusBarOn(dark: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView).let { it.isAppearanceLightStatusBars = !dark; it.isAppearanceLightNavigationBars = !dark }
}

/** Keeps content clear of the status bar, camera cutout and navigation bar. */
fun View.padForSystemBars(side: Int, top: Int = side, bottom: Int = side) {
    setPadding(side, top, side, bottom)
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        v.setPadding(side + b.left, top + b.top, side + b.right, bottom + b.bottom)
        insets
    }
}

/** A full-screen message after a job: a mark, what happened, and what can be done next. */
fun Activity.outcome(mark: String, markColor: Int, title: String, about: String, vararg actions: View): LinearLayout = column().apply {
    addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
    addView(text(mark, 42f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = rounded(markColor, 48); includeFontPadding = false },
        LinearLayout.LayoutParams(dp(96), dp(96)).apply { gravity = Gravity.CENTER_HORIZONTAL })
    addView(text(title, 27f, bold = true).apply { gravity = Gravity.CENTER }, below(20))
    addView(text(about, 16f, Look.SOFT).apply { gravity = Gravity.CENTER }, below(6))
    addView(View(context), LinearLayout.LayoutParams(1, 0, 1.3f))
    actions.forEachIndexed { i, v -> addView(v, below(if (i == 0) 0 else 10)) }
}

/** Fills the screen, and scrolls when large text needs more room than there is. */
fun Activity.page(col: LinearLayout) = ScrollView(this).apply {
    isFillViewport = true; clipToPadding = false; addView(col); padForSystemBars(dp(20), dp(8), dp(16))
}

/** Numbered instructions. */
fun Activity.steps(vararg s: CharSequence): LinearLayout = column().apply {
    s.forEachIndexed { i, words ->
        addView(LinearLayout(context).apply {
            addView(text("${i + 1}", 15f, Look.GREEN, true).apply { gravity = Gravity.CENTER; background = rounded(Look.TINT, 15) }, LinearLayout.LayoutParams(dp(30), dp(30)))
            addView(text(words, 16f).apply { setPadding(0, dp(3), 0, 0) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = dp(12) })
        }, below(if (i == 0) 0 else 14))
    }
}
