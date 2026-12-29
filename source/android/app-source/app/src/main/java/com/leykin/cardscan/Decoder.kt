package com.leykin.cardscan

/**
 * Turns per-frame guesses into logged cards, from two sources:
 *  - corner readings (rank and suit printed in the corner; works for any deck with English indices), and
 *  - the whole-card model, a backup for the deck it was trained on, used only when no corner is clearly readable.
 * Cards are logged in the order they first appeared: the next card often peeks out of the pack before the current one is
 * clear, and logging it first would swap two seats.
 */
class Decoder(private val allowRepeats: Boolean) {
    sealed interface Event { val code: String }
    data class Logged(override val code: String) : Event
    /** Several frames hinted at this card, but not strongly enough, and it has gone. */
    data class Unsure(override val code: String) : Event
    /** A card that was already dealt is being shown again. */
    data class Repeat(override val code: String) : Event

    private class Vote(val t: Long, val q: Float)
    private val corner = HashMap<String, ArrayDeque<Vote>>()
    private val whole = HashMap<String, ArrayDeque<Vote>>()
    private val hints = HashMap<String, ArrayDeque<Vote>>()
    private val firstSeen = HashMap<String, Long>()
    private val lastSeen = HashMap<String, Long>()
    private val waiting = HashMap<String, Long>()       // confirmed card -> when it first appeared
    private val logged = HashMap<String, Long>()        // logged card -> last time it was seen

    /** [corners]: best confidence per card read in this frame. [wholeCode]: whole-card guess, or null. Call for every frame. */
    fun submit(t: Long, corners: Map<String, Float>, wholeCode: String? = null, wholeQ: Float = 0f): List<Event> {
        val out = ArrayList<Event>()
        val sure = corners.filterValues { it >= SURE }
        for ((c, q) in sure) {
            val v = corner.vote(c, t, q)
            if (c in logged) { again(c, t, v)?.let { out += it }; if (c in logged) continue }
            if (q >= CLEAR) { if (t - (lastSeen[c] ?: LONG_AGO) > HOLD_MS) firstSeen[c] = t; lastSeen[c] = t }
            // Three frames, or two very clear ones when the phone runs slowly.
            val slow = v.size >= 2 && v.last().t - v[v.size - 2].t >= 60 && v.minOf { it.q } >= VERY_CLEAR
            if (v.size >= 3 || slow) waiting.putIfAbsent(c, firstSeen[c] ?: t)
        }
        if (sure.isEmpty() && wholeCode != null && wholeCode != NONE && wholeQ >= .5f) {
            val v = whole.vote(wholeCode, t, wholeQ)
            if (v.count { it.q > .85f } >= 3 || (v.size >= 4 && v.sumOf { it.q.toDouble() } >= 2.6)) {
                if (wholeCode in logged) again(wholeCode, t, v)?.let { out += it }
                if (wholeCode !in logged) waiting.putIfAbsent(wholeCode, minOf(firstSeen[wholeCode] ?: t, v.first().t))
            }
        }
        while (waiting.isNotEmpty()) {
            val (c, since) = waiting.minBy { it.value }
            val ahead = firstSeen.any { (d, f) -> d != c && d !in logged && d !in waiting && f < since && t - lastSeen.getValue(d) < HOLD_MS }
            if (ahead) break
            waiting.remove(c); logged[c] = t; hints.remove(c); out += Logged(c)
        }
        // Weaker hints: tell the dealer to show the card again if it left without being logged.
        for ((c, q) in corners) if (q >= .5f && c !in logged) hints.vote(c, t, q)
        if (sure.isEmpty() && wholeCode != null && wholeCode != NONE && wholeQ >= .5f && wholeCode !in logged) hints.vote(wholeCode, t, wholeQ)
        hints.entries.firstOrNull { (c, v) -> t - v.last().t > GONE_MS && c !in waiting }?.let { (c, v) ->
            hints.remove(c); if (v.size >= 4 && c !in logged) out += Unsure(c)
        }
        return out
    }

    /** A logged card in view: silent while it lingers, one event when it comes back. */
    private fun again(c: String, t: Long, v: ArrayDeque<Vote>): Event? {
        val away = t - logged.getValue(c) > AWAY_MS
        if (!away) { logged[c] = t; return null }
        if (v.size < 3) return null
        logged[c] = t
        if (!allowRepeats) return Repeat(c)
        forget(c); firstSeen[c] = t; lastSeen[c] = t; waiting[c] = t
        return null
    }

    private fun HashMap<String, ArrayDeque<Vote>>.vote(c: String, t: Long, q: Float): ArrayDeque<Vote> {
        val v = getOrPut(c) { ArrayDeque() }
        while (v.isNotEmpty() && t - v.first().t > WINDOW_MS) v.removeFirst()
        v.addLast(Vote(t, q)); return v
    }

    /** Undo: the card may be logged again once it is next shown. */
    fun forget(code: String) { listOf(corner, whole, hints, firstSeen, lastSeen, waiting, logged).forEach { it.remove(code) } }

    companion object {
        const val NONE = "none"
        private const val SURE = .80f
        private const val CLEAR = .90f
        private const val VERY_CLEAR = .95f
        private const val WINDOW_MS = 400L
        private const val HOLD_MS = 1000L
        private const val AWAY_MS = 1200L
        private const val GONE_MS = 1300L
        private const val LONG_AGO = Long.MIN_VALUE / 2
    }
}
