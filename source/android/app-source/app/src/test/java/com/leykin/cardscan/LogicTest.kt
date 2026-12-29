package com.leykin.cardscan

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class LogicTest {
    @Test fun deckIsCompleteAndOrdered() {
        assertEquals(52, Card.DECK.map { it.code }.toSet().size)
        assertEquals("SA", Card.DECK.first().code); assertEquals("C2", Card.DECK.last().code)
        assertEquals("10♥", Card.fromCode("HT").label)
    }
    @Test fun dealStartsAtDealersLeftAndGivesThirteenEach() {
        assertEquals(Seat.E, Seat.N.receiverOf(0)); assertEquals(Seat.N, Seat.W.receiverOf(0))
        for (d in Seat.entries) {
            assertEquals(d, d.receiverOf(51))
            assertTrue((0 until 52).groupBy { d.receiverOf(it) }.values.all { it.size == 13 })
        }
    }
    @Test fun blurMatchesHandCalculation() {
        assertEquals(1.045f, Optics.blurOnCardMm(3.3f, 2.4f, 12f, 50f), 0.001f)
        assertEquals(0f, Optics.blurOnCardMm(3.3f, 2.4f, 50f, 50f), 0f)
    }
    /** 57 real frames from the first phone test. In run 1 only SA held a card; in run 2 all but S9 did. */
    @Test fun presenceSeparatesCardsFromEmptyViewOnRealFrames() {
        val dir = java.io.File("src/test/resources/frames")
        org.junit.Assume.assumeTrue("The frames show the owner's home, so they are not in the repository", dir.isDirectory)
        val files = dir.listFiles()!!.associateBy { it.nameWithoutExtension }
        assertEquals(57, files.size)
        fun grid(n: String) = Presence.grid(ByteBuffer.wrap(files.getValue(n).readBytes()), 96, 1, 96, 54)
        for ((run, base) in listOf("run1" to "run1_SK_5", "run2" to "run2_S9_2")) {
            val empty = grid(base)
            files.keys.filter { it.startsWith(run) }.sorted().forEach { n ->
                val hasCard = if (run == "run1") "_SA_" in n else "_S9_" !in n
                val change = Presence.changed(empty, grid(n))
                println("$n ${"%.3f".format(change)}")
                assertEquals("$n changed $change", hasCard, change >= Presence.PRESENT)
            }
        }
        assertTrue("moving card is not steady", Presence.changed(grid("run2_SA_1"), grid("run2_SA_2")) > Presence.STEADY)
        assertTrue("held card is steady", Presence.changed(grid("run2_SQ_4"), grid("run2_SQ_5")) < Presence.STEADY)
    }
    @Test fun sharpEdgesScoreHigherThanBlurredAndStrideIsRespected() {
        fun img(f: (Int) -> Int): ByteBuffer { // 64x64 pixels, row stride 80, padding filled with noise
            val b = ByteArray(80 * 64) { if (it % 2 == 0) 0 else -1 }
            for (r in 0 until 64) for (c in 0 until 64) b[r * 80 + c] = f(c).toByte()
            return ByteBuffer.wrap(b)
        }
        val sharp = Frame.stats(img { if (it < 32) 0 else 255 }, 80, 1, 64, 64, 1)
        val soft = Frame.stats(img { (it * 4).coerceAtMost(255) }, 80, 1, 64, 64, 1)
        assertTrue(sharp.sharpness > 100 * soft.sharpness)
        assertEquals(0.0, Frame.stats(img { 90 }, 80, 1, 64, 64, 1).sharpness, 0.0)
    }
}
