package com.leykin.cardscan

import org.bridgecards.recognizer.CardReader
import org.bridgecards.recognizer.CornerDecoder
import org.bridgecards.recognizer.Frame
import org.bridgecards.recognizer.OnnxCornerModels
import kotlin.math.hypot

/**
 * Reads every visible corner of a fanned hand. The corner finder works on a small copy of the picture, where thirteen
 * overlapping corners are tiny, so it also looks at overlapping sections at twice the zoom.
 * Uses its own copies of the corner models, further trained on fans.
 */
class FanReader(detector: ByteArray, classifier: ByteArray) : AutoCloseable {
    /** [x], [y]: place in the frame, 0 to 1. */
    class Seen(val code: String, val confidence: Float, val x: Float, val y: Float)

    private val models = OnnxCornerModels(detector, classifier, Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
    private val reader = CardReader(models, CornerDecoder(maxCorners = 40))
    private var section = ByteArray(0)

    /** The best look at each card, by model code ("QD"). [frame] should be landscape RGBA. */
    fun read(frame: Frame): Map<String, Seen> {
        val all = ArrayList<Pair<Seen, Float>>() // with the corner's height in frame pixels
        fun take(f: Frame, x0: Int, y0: Int) {
            for (r in reader.read(f)) {
                all += Seen("${r.card.rank.pbn}${r.card.suit.pbn}", r.confidence, (x0 + r.corner.x) / frame.width, (y0 + r.corner.y) / frame.height) to r.corner.height
            }
        }
        take(frame, 0, 0)
        val w = frame.width / 2; val h = frame.height / 2
        if (section.size < w * h * 4) section = ByteArray(w * h * 4)
        for (iy in 0..2) for (ix in 0..2) {
            val x0 = ix * (frame.width - w) / 2; val y0 = iy * (frame.height - h) / 2
            for (y in 0 until h) System.arraycopy(frame.rgba, (y0 + y) * frame.rowStride + x0 * 4, section, y * w * 4, w * 4)
            take(Frame(section, w, h, w * 4), x0, y0)
        }
        // One printed corner is one card: where sections overlap and disagree, the most confident reading wins.
        val best = HashMap<String, Seen>(); val kept = ArrayList<Pair<Seen, Float>>()
        for (a in all.sortedByDescending { it.first.confidence }) {
            val s = a.first
            if (kept.any { (k, h) -> hypot((k.x - s.x) * frame.width, (k.y - s.y) * frame.height) < .3f * maxOf(h, a.second) }) continue
            kept += a; best.putIfAbsent(s.code, s)
        }
        return best
    }

    override fun close() = models.close()
}
