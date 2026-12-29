package org.bridgecards.recognizer

/** Order matches the classifier outputs. */
enum class Rank(val label: String, val pbn: Char) {
    ACE("A", 'A'), TWO("2", '2'), THREE("3", '3'), FOUR("4", '4'), FIVE("5", '5'), SIX("6", '6'), SEVEN("7", '7'),
    EIGHT("8", '8'), NINE("9", '9'), TEN("10", 'T'), JACK("J", 'J'), QUEEN("Q", 'Q'), KING("K", 'K')
}

/** Order matches the classifier outputs. */
enum class Suit(val symbol: String, val pbn: Char, val isRed: Boolean) {
    CLUBS("♣", 'C', false), DIAMONDS("♦", 'D', true), HEARTS("♥", 'H', true), SPADES("♠", 'S', false)
}

data class Card(val rank: Rank, val suit: Suit) {
    /** 0..51, usable as an array index. */
    val index: Int get() = suit.ordinal * 13 + rank.ordinal
    override fun toString() = rank.label + suit.symbol

    companion object {
        fun fromIndex(i: Int) = Card(Rank.entries[i % 13], Suit.entries[i / 13])
    }
}
