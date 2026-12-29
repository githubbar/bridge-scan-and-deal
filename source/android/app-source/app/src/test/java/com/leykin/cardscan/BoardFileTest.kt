package com.leykin.cardscan

import org.junit.Assert.*
import org.junit.Test

class BoardFileTest {
    private fun Board.held(s: Seat) = hand(s).values.joinToString(".")

    @Test fun readsPbn() {
        val r = BoardFile.parse("""% PBN 2.1
            [Event "Club game"]
            [Board "7"]
            [Dealer "S"]
            [Vulnerable "All"]
            [Deal "N:K62.T9.542.Q9874 J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2"]
            [Event "#"]
            [Board "8"]
            [Deal "E:J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2 -"]
            """)
        assertEquals("PBN", r.format); assertEquals(emptyList<String>(), r.problems); assertEquals(listOf("7", "8"), r.boards.map { it.number })
        val b = r.boards[0]; assertEquals(Seat.S, b.dealer); assertEquals("All", b.vulnerable)
        assertEquals("K62.T9.542.Q9874", b.held(Seat.N)); assertEquals("QT.KQ7642.KT7.J2", b.held(Seat.W))
        assertEquals(b.plan, r.boards[1].plan)                                             // other first seat, one hand left out
        assertEquals(Seat.W, r.boards[1].dealer); assertEquals("None", r.boards[1].vulnerable) // standard for board 8
    }
    @Test fun readsLin() {
        // Same layout as Bridge Base files: South, West, North; East is left out.
        val r = BoardFile.parse("qx|o7|md|1SA9874HA3DQ93CA63,SQTHKQ7642DKT7CJ2,SK62HT9D542CQ9874|rh||ah|Board 7|sv|b|pg||\n" +
            "qx|c7|md|1SA9874HA3DQ93CA63,SQTHKQ7642DKT7CJ2,SK62HT9D542CQ9874|rh||ah|Board 7|sv|b|pg||")
        assertEquals("LIN", r.format); assertEquals(1, r.boards.size); val b = r.boards[0]
        assertEquals("7", b.number); assertEquals(Seat.S, b.dealer); assertEquals("All", b.vulnerable)
        assertEquals("J53.J85.AJ86.KT5", b.held(Seat.E)); assertEquals("K62.T9.542.Q9874", b.held(Seat.N))
    }
    @Test fun standardDealerAndVulnerability() {
        val deal = "[Deal \"N:K62.T9.542.Q9874 J53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2\"]\n"
        val r = BoardFile.parse((1..17).joinToString("") { "[Board \"$it\"]\n$deal" }).boards
        assertEquals("None NS EW All NS EW All None EW All None NS All None NS EW None", r.joinToString(" ") { it.vulnerable })
        assertEquals("NESWNESWNESWNESWN", r.joinToString("") { "${it.dealer}" })
    }
    @Test fun badBoardsAreReportedNotDealt() {
        val r = BoardFile.parse("[Board \"1\"]\n[Deal \"N:K62.T9.542.Q9874 K53.J85.AJ86.KT5 A9874.A3.Q93.A63 QT.KQ7642.KT7.J2\"]")
        assertEquals(0, r.boards.size); assertTrue(r.problems[0], "K♠ appears twice" in r.problems[0])
        assertEquals("unknown", BoardFile.parse("hello").format)
    }
    @Test fun writesPbnItCanRead() {
        val l = HandLog(Seat.W, Card.DECK.toMutableList(), HandLog.randomPlan(java.util.Random(1)))
        val b = BoardFile.parse(BoardFile.write("Club \"A\"", "2026.12.27", listOf(l.toBoard(12)))).boards.single()
        assertEquals(l.plan, b.plan); assertEquals("12", b.number); assertEquals("NS", b.vulnerable); assertEquals(Seat.W, b.dealer)
    }
    @Test fun fanNeedsThirteenSteadyCards() {
        val hand = Card.DECK.shuffled(java.util.Random(2)).take(13); val h = HandCollector(emptySet())
        for (i in 0..4) assertNull(h.submit(i * 200L, hand.take(12).associateWith { .9f }))   // one card still hidden
        var got: List<Card>? = null; var t = 1000L
        while (got == null && t < 5000) { got = h.submit(t, (hand + (if (t == 1200L) listOf((Card.DECK - hand.toSet())[0]) else emptyList())).associateWith { .9f }); t += 200 }
        assertEquals(hand.toSet(), got!!.toSet())
        assertEquals(emptyList<Card>(), HandCollector(hand.toSet()).also { it.submit(0, hand.associateWith { .9f }) }.found)
    }
}
