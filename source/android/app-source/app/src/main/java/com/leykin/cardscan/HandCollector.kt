package com.leykin.cardscan

/** Gathers one 13-card hand from many looks at a fan. Cards already in other hands are ignored. */
class HandCollector(private val taken: Set<Card>) {
    private class Votes { var n = 0; var weight = 0.0 }
    private val votes = HashMap<Card, Votes>()
    private var steadySince = -1L

    /** Cards seen often enough to count, best first. */
    val found: List<Card> get() = votes.filter { it.value.n >= NEEDED }.entries.sortedByDescending { it.value.weight }.map { it.key }

    /** [seen]: confidence per card in one picture. Returns the hand once it is certain. */
    fun submit(t: Long, seen: Map<Card, Float>): List<Card>? {
        for ((c, q) in seen) if (q >= SURE && c !in taken) votes.getOrPut(c) { Votes() }.let { it.n++; it.weight += q }
        val f = found
        val clear = when {
            f.size < 13 -> false
            // A card seen far less often than the rest may be a misread standing in for a hidden one.
            f.size == 13 -> votes.getValue(f[12]).weight >= .34 * votes.getValue(f[6]).weight
            // An occasional misread shows up far less often than the real cards.
            else -> votes.getValue(f[12]).weight >= 3 * votes.getValue(f[13]).weight
        }
        if (!clear) { steadySince = -1; return null }
        if (steadySince < 0) steadySince = t
        return if (t - steadySince >= STEADY_MS) f.take(13) else null
    }

    val tooMany get() = found.size > 13

    companion object { const val SURE = .8f; const val NEEDED = 3; const val STEADY_MS = 500L }
}
