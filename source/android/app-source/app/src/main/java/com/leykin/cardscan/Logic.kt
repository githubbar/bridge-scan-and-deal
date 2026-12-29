package com.leykin.cardscan

import java.nio.ByteBuffer
import kotlin.math.abs

/** Pure logic with no Android dependencies, so it can be unit tested. */

enum class Suit(val code: Char, val symbol: String, val spoken: String) {
    SPADES('S', "♠", "spades"), HEARTS('H', "♥", "hearts"),
    DIAMONDS('D', "♦", "diamonds"), CLUBS('C', "♣", "clubs")
}

data class Card(val suit: Suit, val rank: Char) {
    /** File-safe code: suit then rank, e.g. "HT" is the ten of hearts. */
    val code get() = "${suit.code}$rank"
    val label get() = "${if (rank == 'T') "10" else rank.toString()}${suit.symbol}"
    val spoken get() = "${RANK_WORDS.getValue(rank)} of ${suit.spoken}"

    companion object {
        private val RANK_WORDS = mapOf(
            'A' to "ace", 'K' to "king", 'Q' to "queen", 'J' to "jack", 'T' to "ten", '9' to "nine", '8' to "eight",
            '7' to "seven", '6' to "six", '5' to "five", '4' to "four", '3' to "three", '2' to "two"
        )
        /** Order used for both tests: spades A..2, hearts A..2, diamonds A..2, clubs A..2. */
        val DECK: List<Card> = Suit.entries.flatMap { s -> "AKQJT98765432".map { Card(s, it) } }
        fun fromCode(code: String) = DECK.first { it.code == code }
    }
}

enum class Seat(val word: String) {
    N("North"), E("East"), S("South"), W("West");
    /** Seat receiving the card at [index] (0-based) when this seat deals: dealer's left gets the first card. */
    fun receiverOf(index: Int): Seat = entries[(ordinal + 1 + index) % 4]
}

object Optics {
    /**
     * Approximate blur-spot diameter on the card, in mm, for a lens focused at [focusedAtCm].
     * Thin-lens geometry: aperture * |1 - card / focus|.
     */
    fun blurOnCardMm(focalMm: Float, fNumber: Float, cardCm: Float, focusedAtCm: Float): Float =
        focalMm / fNumber * abs(1 - cardCm / focusedAtCm)
}

object Frame {
    data class Stats(val sharpness: Double, val meanLuma: Double)

    /** Variance of the Laplacian plus mean brightness of a luma plane, sampling every [step] pixels. */
    fun stats(y: ByteBuffer, rowStride: Int, pixelStride: Int, w: Int, h: Int, step: Int = 3): Stats {
        fun p(cx: Int, cy: Int) = y.get(cy * rowStride + cx * pixelStride).toInt() and 0xFF
        var n = 0; var sum = 0.0; var sq = 0.0; var luma = 0.0
        var r = 1
        while (r < h - 1) {
            var c = 1
            while (c < w - 1) {
                val v = p(c, r)
                val lap = (4 * v - p(c - 1, r) - p(c + 1, r) - p(c, r - 1) - p(c, r + 1)).toDouble()
                sum += lap; sq += lap * lap; luma += v; n++
                c += step
            }
            r += step
        }
        if (n == 0) return Stats(0.0, 0.0)
        val mean = sum / n
        return Stats(sq / n - mean * mean, luma / n)
    }
}

/**
 * Detects a card (or hand) over the camera by comparing a coarse brightness grid with the empty view.
 * Dividing out the median ratio ignores auto-exposure changes, which affect every cell alike.
 */
object Presence {
    private const val COLS = 48
    private const val ROWS = 27
    /** In the first phone test, empty frames changed at most 1.2% of cells and card frames at least 11%. */
    const val PRESENT = 0.06
    const val STEADY = 0.04

    fun grid(y: ByteBuffer, rowStride: Int, pixelStride: Int, w: Int, h: Int): FloatArray {
        val out = FloatArray(COLS * ROWS)
        for (r in 0 until ROWS) for (c in 0 until COLS) {
            val x0 = c * w / COLS; val x1 = (c + 1) * w / COLS
            val y0 = r * h / ROWS; val y1 = (r + 1) * h / ROWS
            val sx = maxOf(1, (x1 - x0) / 10); val sy = maxOf(1, (y1 - y0) / 10)
            var sum = 0; var n = 0
            for (py in y0 until y1 step sy) for (px in x0 until x1 step sx) {
                sum += y.get(py * rowStride + px * pixelStride).toInt() and 0xFF; n++
            }
            out[r * COLS + c] = sum.toFloat() / n
        }
        return out
    }

    /** Fraction of cells whose brightness, relative to the rest of the frame, differs from [base]. */
    fun changed(base: FloatArray, now: FloatArray): Double {
        val ratio = FloatArray(base.size) { (now[it] + 8) / (base[it] + 8) }
        val median = ratio.sortedArray()[ratio.size / 2]
        return ratio.count { abs(kotlin.math.ln(it / median)) > 0.35f }.toDouble() / ratio.size
    }
}
