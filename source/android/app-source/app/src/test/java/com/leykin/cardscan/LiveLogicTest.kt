package com.leykin.cardscan

import org.junit.Assert.*
import org.junit.Test

class LiveLogicTest {
    private fun Decoder.run(from: Long, n: Int, code: String?, q: Float) = (0 until n).flatMap { submit(from + it * 33L, if (code == null) emptyMap() else mapOf(code to q)) }

    @Test fun beepsOncePerCardAndOncePerShowing() {
        val d = Decoder(false)
        assertEquals(listOf(Decoder.Logged("QS")), d.run(0, 60, "QS", .95f))      // held for two seconds: one beep
        assertEquals(emptyList<Any>(), d.run(2000, 60, null, 0f))
        assertEquals(listOf(Decoder.Repeat("QS")), d.run(5000, 30, "QS", .95f))   // shown again in the same deal
        d.forget("QS"); assertEquals(listOf(Decoder.Logged("QS")), d.run(8000, 10, "QS", .95f))
    }
    @Test fun tryModeBeepsAgainAfterTheCardLeaves() {
        val d = Decoder(true)
        assertEquals(1, d.run(0, 60, "TH", .9f).size); d.run(2000, 50, null, 0f)
        assertEquals(listOf(Decoder.Logged("TH")), d.run(4000, 60, "TH", .9f))
    }
    @Test fun weakAgreementIsReportedAsUnsureNotLogged() {
        val d = Decoder(false)
        assertEquals(emptyList<Any>(), d.run(0, 5, "7H", .6f))
        assertEquals(listOf(Decoder.Unsure("7H")), d.run(200, 60, null, 0f))
        assertEquals(emptyList<Any>(), d.run(3000, 2, "7H", .99f))                // two frames are not enough
    }
    @Test fun aPeekingCardWaitsForTheOneAheadOfIt() {
        val d = Decoder(false); val got = ArrayList<Decoder.Event>()
        fun f(i: Int, vararg c: String) { got += d.submit(i * 33L, c.associateWith { .96f }) }
        f(0, "AH"); f(1, "AH", "5C"); for (i in 2..14) f(i, "5C")   // fingers hide the ace, the five shows in the pack
        assertEquals(emptyList<Any>(), got)
        for (i in 15..20) f(i, "AH"); for (i in 40..45) f(i, "5C")
        assertEquals(listOf(Decoder.Logged("AH"), Decoder.Logged("5C")), got)
    }
    @Test fun aSingleMisreadOnlyDelaysTheRealCard() {
        val d = Decoder(false); val got = ArrayList<Decoder.Event>()
        got += d.submit(0, mapOf("QD" to .95f)); for (i in 1..60) got += d.submit(i * 33L, mapOf("6D" to .96f))
        assertEquals(listOf(Decoder.Logged("6D")), got)
    }
    @Test fun wholeCardModelIsSilentWhileACornerIsClear() {
        val d = Decoder(false); val got = ArrayList<Decoder.Event>()
        for (i in 0..5) got += d.submit(i * 33L, mapOf("9C" to .97f), "KS", .99f)
        assertEquals(listOf(Decoder.Logged("9C")), got)
        for (i in 60..65) got += d.submit(i * 33L, emptyMap(), "KS", .95f)
        assertEquals(Decoder.Logged("KS"), got.last())
    }
    @Test fun arrowsFollowTheTable() {
        // The dealer faces the middle of the table, so the next player clockwise is on the left.
        assertEquals(listOf(Direction.LEFT, Direction.ACROSS, Direction.RIGHT, Direction.YOU), listOf(Seat.E, Seat.S, Seat.W, Seat.N).map { Direction.of(it, Seat.N) })
        // From South, the arrows match the usual bridge diagram.
        assertEquals(listOf(Direction.ACROSS, Direction.RIGHT, Direction.YOU, Direction.LEFT), listOf(Seat.N, Seat.E, Seat.S, Seat.W).map { Direction.of(it, Seat.S) })
        for (d in Seat.entries) assertEquals(Direction.LEFT, Direction.of(d.receiverOf(0), d))
    }
    @Test fun handsAndPbn() {
        val log = HandLog(Seat.W, Card.DECK.toMutableList())                       // sorted deck, West deals: North gets A♠
        assertTrue(log.complete); assertEquals("A", log.hand(Seat.N).getValue(Suit.SPADES).take(1))
        val pbn = BoardFile.write("", "", listOf(log.toBoard(1))); val deal = Regex("N:([^\"]*)").find(pbn)!!.groupValues[1].split(" ")
        assertEquals(4, deal.size); assertTrue(deal.all { h -> h.count { it != '.' } == 13 && h.count { it == '.' } == 3 })
        assertEquals("AT62", deal[0].substringBefore('.'))
        val dir = java.nio.file.Files.createTempDirectory("h").toFile(); log.save(dir)
        assertEquals(log.cards, HandLog.load(dir).cards); assertEquals(Seat.W, HandLog.load(dir).dealer)
        log.cards.removeAt(5); log.save(dir); assertFalse(log.complete)
        assertEquals("DQ", HandLog.fromModel("QD")!!.code); assertNull(HandLog.fromModel("X1"))
    }
}
