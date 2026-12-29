package org.bridgecards.recognizer

enum class Hint { NO_CARD, HOLD_STEADY, ONE_CARD_AT_A_TIME, CARD_READ }

/**
 * Turns noisy per-frame readings into exactly one event per presented card.
 *
 * Tuned for dealing from the bottom of a held pack: while the bottom card slides away, its own corner and the corner of
 * the next card are both in view. The card already announced is ignored, so the next one can be announced early. If two
 * cards that are both new are visible, nothing is announced until only one is left.
 *
 * @param eachCardOnce set true while dealing a board: a card already announced is not announced again until [reset].
 */
class CardTracker(
    private val eachCardOnce: Boolean = false,
    private val minConfidence: Float = 0.80f,
    private val framesNeeded: Int = 3,
    private val forgetAfterMs: Long = 700,
) {
    /** Last card announced. It stays set after the card leaves, so the screen can keep showing it. */
    var current: Card? = null
        private set
    var hint: Hint = Hint.NO_CARD
        private set

    private val announced = HashSet<Card>()
    private var candidate: Card? = null
    private var votes = 0
    private var misses = 0
    private var currentSeenAt = Long.MIN_VALUE / 2

    /** Returns a card the moment it is confirmed, otherwise null. */
    fun update(readings: List<Reading>, timeMs: Long): Card? {
        val best = HashMap<Card, Float>()
        for (r in readings) best[r.card] = 1 - (1 - (best[r.card] ?: 0f)) * (1 - r.confidence)   // two corners agreeing
        val sure = best.filterValues { it >= minConfidence }.keys

        val onScreen = current
        val currentStillHere = onScreen != null && timeMs - currentSeenAt < forgetAfterMs
        if (currentStillHere && onScreen in sure) currentSeenAt = timeMs
        val fresh = sure.filter { (it != onScreen || !currentStillHere) && !(eachCardOnce && it in announced) }

        hint = when {
            fresh.size > 1 -> Hint.ONE_CARD_AT_A_TIME
            fresh.size == 1 -> Hint.HOLD_STEADY
            sure.isNotEmpty() -> Hint.CARD_READ
            readings.isNotEmpty() -> Hint.HOLD_STEADY
            else -> Hint.NO_CARD
        }
        if (fresh.size != 1) {
            // one bad frame does not throw the votes away; two in a row do
            if (fresh.size > 1 || ++misses > 1) { candidate = null; votes = 0 }
            return null
        }
        misses = 0
        val c = fresh[0]
        if (c == candidate) votes++ else { candidate = c; votes = 1 }
        if (votes < framesNeeded) return null
        candidate = null; votes = 0
        current = c; currentSeenAt = timeMs; announced += c; hint = Hint.CARD_READ
        return c
    }

    /** Start a new board. */
    fun reset() { current = null; candidate = null; votes = 0; misses = 0; announced.clear(); hint = Hint.NO_CARD }

    /** Undo: allow [card] to be announced again, e.g. after a wrong read. */
    fun forget(card: Card) { announced -= card; if (current == card) current = null }
}
