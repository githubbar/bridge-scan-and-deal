package org.bridgecards.recognizer

/** The two networks. The app runs them with ONNX Runtime; tests can plug in anything. */
interface CornerModels {
    /** [rgb] is 288 x 384 x 3 bytes. Returns 6 x 72 x 96 floats. */
    fun detect(rgb: ByteArray): FloatArray
    /** [rgb] is n crops of 64 x 48 x 3 bytes. Returns n x 18 probabilities: 13 ranks, "not an index", 4 suits. */
    fun classify(rgb: ByteArray, n: Int): FloatArray
}

data class Reading(val card: Card, val confidence: Float, val corner: Corner)

/** Reads every visible corner index in a single frame. Stateless; [CardTracker] adds the time dimension. */
class CardReader(private val models: CornerModels, private val decoder: CornerDecoder = CornerDecoder()) {
    private val detIn = ByteArray(FrameOps.DET_W * FrameOps.DET_H * 3)

    fun read(frame: Frame): List<Reading> {
        val corners = decoder.decode(models.detect(FrameOps.toDetectorInput(frame, detIn)), FrameOps.detectorScale(frame))
        if (corners.isEmpty()) return emptyList()
        val size = FrameOps.CROP_W * FrameOps.CROP_H * 3
        val crops = ByteArray(size * corners.size)
        corners.forEachIndexed { i, c -> FrameOps.cropCorner(frame, c, crops, i * size) }
        val p = models.classify(crops, corners.size)
        return corners.mapIndexedNotNull { i, c ->
            val b = i * 18
            val rank = (0..13).maxByOrNull { p[b + it] }!!
            if (rank == 13) return@mapIndexedNotNull null
            val suit = (0..3).maxByOrNull { p[b + 14 + it] }!!
            Reading(Card(Rank.entries[rank], Suit.entries[suit]), p[b + rank] * p[b + 14 + suit], c)
        }
    }
}
