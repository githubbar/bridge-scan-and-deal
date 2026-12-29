package com.leykin.cardscan

import java.io.File
import java.util.Random

/**
 * A deal in progress or finished: cards in the order they were read.
 *  - In turn ([plan] is null): the seat follows from the order, starting at the dealer's left.
 *  - Planned: [plan] says which seat holds each card, so the order does not matter. It is complete in advance for a board
 *    from a file or a random deal, and grows as fanned hands are read.
 */
class HandLog(
    val dealer: Seat, val cards: MutableList<Card> = mutableListOf(), val plan: MutableMap<Card, Seat>? = null,
    val board: String = "?", val vulnerable: String = "?",
) {
    fun seatOf(index: Int) = plan?.getValue(cards[index]) ?: dealer.receiverOf(index)
    val missing get() = Card.DECK - cards.toSet()
    val complete get() = cards.size == 52 && missing.isEmpty() && Seat.entries.all { count(it) == 13 }
    fun count(seat: Seat) = cards.indices.count { seatOf(it) == seat }

    fun hand(seat: Seat): Map<Suit, String> = Suit.entries.associateWith { s ->
        cards.filterIndexed { i, c -> seatOf(i) == seat && c.suit == s }.map { it.rank }
            .sortedBy { ORDER.indexOf(it) }.joinToString("")
    }

    /** High-card points: ace 4, king 3, queen 2, jack 1. */
    fun points(seat: Seat) = cards.indices.filter { seatOf(it) == seat }.sumOf { maxOf(0, 4 - ORDER.indexOf(cards[it].rank)) }

    /** The finished deal as a numbered board, with the standard dealer and vulnerability for that number. */
    fun toBoard(n: Int): Board {
        check(complete) { "only a complete deal can become a board" }
        return Board("$n", BoardFile.dealerOf(n), BoardFile.vulnerableOf(n), cards.indices.associate { cards[it] to seatOf(it) })
    }

    fun save(dir: File) {
        File(dir, FILE).writeText("order,card,seat,dealer\n" + cards.withIndex().joinToString("") { (i, c) ->
            "${i + 1},${c.code},${seatOf(i)},$dealer\n"
        })
        plan?.let { p -> File(dir, PLAN).writeText("card,seat\n" + p.entries.joinToString("") { "${it.key.code},${it.value}\n" }) }
        File(dir, BOARD).writeText("$board\n$vulnerable\n$dealer\n")
    }

    companion object {
        const val FILE = "live.csv"
        private const val PLAN = "plan.csv"
        private const val BOARD = "board.txt"
        private const val ORDER = "AKQJT98765432"

        /** A fair random deal: 13 cards to each seat. */
        fun randomPlan(random: Random): MutableMap<Card, Seat> =
            Card.DECK.shuffled(random).mapIndexed { i, c -> c to Seat.entries[i % 4] }.toMap(LinkedHashMap())

        fun load(dir: File): HandLog {
            fun rows(name: String) = File(dir, name).readLines().drop(1).map { it.split(",") }
            val r = rows(FILE).filter { it.size == 4 }
            val plan = if (File(dir, PLAN).exists()) rows(PLAN).filter { it.size == 2 }
                .associateTo(LinkedHashMap()) { Card.fromCode(it[0]) to Seat.valueOf(it[1]) } else null
            val b = File(dir, BOARD).takeIf { it.exists() }?.readLines()
            val dealer = b?.getOrNull(2)?.let { Seat.valueOf(it) } ?: r.firstOrNull()?.let { Seat.valueOf(it[3]) } ?: Seat.N
            return HandLog(dealer, r.map { Card.fromCode(it[1]) }.toMutableList(), plan, b?.getOrNull(0) ?: "?", b?.getOrNull(1) ?: "?")
        }
        /** The models write rank then suit ("QD"); null for jokers. */
        fun fromModel(code: String): Card? = Card.DECK.firstOrNull { it.rank == code[0] && it.suit.code == code[1] }
    }
}
