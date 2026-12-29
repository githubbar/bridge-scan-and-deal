package com.leykin.cardscan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** An aiming aid that gives nothing away: the camera's view as an empty frame, with a dot where each corner was read. */
class DotsView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dots = emptyList<Pair<Float, Float>>()

    /** Places from 0 to 1, already upright as the person holding the phone sees them. */
    fun show(d: List<Pair<Float, Float>>) { dots = d; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val h = height - 4f; val w = minOf(width - 4f, h * 3 / 4); val x0 = (width - w) / 2
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = Look.LINE
        canvas.drawRoundRect(x0, 2f, x0 + w, 2f + h, 24f, 24f, paint)
        paint.style = Paint.Style.FILL; paint.color = Look.GREEN
        for ((x, y) in dots) canvas.drawCircle(x0 + x * w, 2f + y * h, w * .022f, paint)
    }
}
