package org.bridgecards.recognizer

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln

/** Turns the detector's 6 x 72 x 96 output (heat logit, dx, dy, ln(h/16), upX, upY) into a short list of corners. */
class CornerDecoder(private val minScore: Float = 0.30f, private val maxCorners: Int = 6) {
    private val w = FrameOps.DET_W / STRIDE
    private val h = FrameOps.DET_H / STRIDE
    private val minLogit = ln(minScore / (1 - minScore))

    fun decode(o: FloatArray, scale: Float): List<Corner> {
        require(o.size == 6 * w * h) { "unexpected detector output size ${o.size}" }
        val n = w * h
        val found = ArrayList<Corner>()
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val v = o[i]
            if (v < minLogit || !isPeak(o, x, y, v)) continue
            val ux = o[4 * n + i]; val uy = o[5 * n + i]
            val len = hypot(ux, uy)
            if (len < 0.3f) continue                                   // no clear direction: not an index
            found += Corner(
                (x + .5f + o[n + i]) * STRIDE / scale, (y + .5f + o[2 * n + i]) * STRIDE / scale,
                ux / len, uy / len, 16f * exp(o[3 * n + i].coerceIn(-2f, 4f)) / scale, 1f / (1f + exp(-v))
            )
        }
        found.sortByDescending { it.score }
        val keep = ArrayList<Corner>()
        for (c in found) {
            if (keep.size == maxCorners) break
            if (keep.none { hypot(it.x - c.x, it.y - c.y) < 0.4f * maxOf(it.height, c.height) }) keep += c
        }
        return keep
    }

    private fun isPeak(o: FloatArray, x: Int, y: Int, v: Float): Boolean {
        for (yy in maxOf(0, y - 1)..minOf(h - 1, y + 1)) for (xx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
            if (o[yy * w + xx] > v) return false
        }
        return true
    }

    private companion object { const val STRIDE = 4 }
}
