package com.leykin.cardscan

import org.bridgecards.recognizer.CardReader
import org.bridgecards.recognizer.Frame
import org.bridgecards.recognizer.OnnxCornerModels

/** The BridgeCardReader project's corner models, reduced to one confidence per card. */
class CornerReader(detector: ByteArray, classifier: ByteArray) : AutoCloseable {
    private val models = OnnxCornerModels(detector, classifier)
    private val reader = CardReader(models)

    fun read(rgba: ByteArray, width: Int, height: Int, rowStride: Int): Map<String, Float> {
        val best = HashMap<String, Float>()
        for (r in reader.read(Frame(rgba, width, height, rowStride)))
            best.merge("${r.card.rank.pbn}${r.card.suit.pbn}", r.confidence) { a, b -> 1 - (1 - a) * (1 - b) } // two corners agreeing
        return best
    }

    override fun close() = models.close()
}
