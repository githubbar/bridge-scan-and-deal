package org.bridgecards.recognizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTrackerTest {
    private val corner = Corner(0f, 0f, 0f, -1f, 50f, 1f)
    private val nineC = Card(Rank.NINE, Suit.CLUBS); private val queenH = Card(Rank.QUEEN, Suit.HEARTS); private val twoS = Card(Rank.TWO, Suit.SPADES)
    private fun see(vararg c: Card, conf: Float = .95f) = c.map { Reading(it, conf, corner) }
    private var t = 0L
    /** Feeds the same view [n] times at 30 fps and returns what was announced. */
    private fun CardTracker.feed(n: Int, r: List<Reading>) = (1..n).mapNotNull { t += 33; update(r, t) }

    @Test fun oneEventPerCard() = assertEquals(listOf(nineC), CardTracker().feed(60, see(nineC)))

    @Test fun oneBadFrameIsNotACard() {
        val k = CardTracker()
        assertEquals(emptyList<Card>(), k.feed(1, see(twoS)))
        assertEquals(listOf(nineC), k.feed(5, see(nineC)))
    }

    @Test fun nextCardIsAnnouncedWhileTheOldOneSlidesAway() {
        val k = CardTracker(eachCardOnce = true)
        assertEquals(listOf(nineC), k.feed(5, see(nineC)))
        assertEquals(listOf(queenH), k.feed(5, see(nineC, queenH)))
        assertEquals(emptyList<Card>(), k.feed(30, see(queenH)))
    }

    @Test fun twoUnknownCardsWait() {
        val k = CardTracker()
        assertEquals(emptyList<Card>(), k.feed(30, see(nineC, queenH)))
        assertEquals(Hint.ONE_CARD_AT_A_TIME, k.hint)
        assertEquals(listOf(queenH), k.feed(5, see(queenH)))
    }

    @Test fun weakReadingsNeverCount() = assertEquals(emptyList<Card>(), CardTracker().feed(60, see(nineC, conf = .6f)))

    @Test fun twoWeakCornersThatAgreeDoCount() = assertEquals(listOf(nineC), CardTracker().feed(5, see(nineC, nineC, conf = .7f)))

    @Test fun shortDropoutDoesNotRepeatTheCard() {
        val k = CardTracker()
        k.feed(5, see(nineC)); k.feed(10, emptyList())
        assertEquals(emptyList<Card>(), k.feed(10, see(nineC)))
    }

    @Test fun cardShownAgainLater() {
        val free = CardTracker(); free.feed(5, see(nineC)); free.feed(40, emptyList())
        assertEquals(listOf(nineC), free.feed(10, see(nineC)))
        val dealing = CardTracker(eachCardOnce = true); dealing.feed(5, see(nineC)); dealing.feed(40, emptyList())
        assertEquals(emptyList<Card>(), dealing.feed(10, see(nineC)))
        dealing.forget(nineC)
        assertEquals(listOf(nineC), dealing.feed(10, see(nineC)))
    }

    @Test fun resetClears() {
        val k = CardTracker(eachCardOnce = true); k.feed(5, see(nineC)); k.reset()
        assertNull(k.current)
        assertEquals(listOf(nineC), k.feed(5, see(nineC)))
    }
}
