package com.leykin.cardscan

/** One complete board: who holds each card. [dealt] means it has been dealt out with real cards. */
class Board(val number: String, val dealer: Seat, val vulnerable: String, val plan: Map<Card, Seat>, var dealt: Boolean = false) {
    fun hand(seat: Seat): Map<Suit, String> = Suit.entries.associateWith { s ->
        Card.DECK.filter { it.suit == s && plan[it] == seat }.joinToString("") { it.rank.toString() }
    }
    fun points(seat: Seat) = plan.entries.filter { it.value == seat }.sumOf { maxOf(0, 4 - "AKQJT98765432".indexOf(it.key.rank)) }
    fun sameDeal(o: Board) = plan == o.plan
    fun copy(number: String = this.number, dealer: Seat = this.dealer, vulnerable: String = this.vulnerable, plan: Map<Card, Seat> = this.plan) =
        Board(number, dealer, vulnerable, plan, dealt)
    val title get() = "Board $number"
    val dealerWords get() = "${dealer.word} deals"
    val vulnerableWords get() = when (vulnerable) {
        "None" -> "None vulnerable"; "NS" -> "North-South vulnerable"; "EW" -> "East-West vulnerable"; "All" -> "Both sides vulnerable"; else -> "Vulnerability not given"
    }
}

/** Reads PBN (Portable Bridge Notation) and LIN (Bridge Base Online) files. The format is recognised from the content. */
object BoardFile {
    class Result(val format: String, val boards: List<Board>, val problems: List<String>)

    fun parse(raw: String): Result {
        val text = raw.removePrefix("\uFEFF")
        val pbn = Regex("\\[\\s*Deal\\s+\"", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val lin = Regex("(^|[|\\s])md\\|", RegexOption.IGNORE_CASE).containsMatchIn(text)
        val problems = ArrayList<String>()
        val boards = when { pbn -> pbn(text, problems); lin -> lin(text, problems); else -> emptyList() }
        // Result files repeat a board once per table.
        return Result(if (pbn) "PBN" else if (lin) "LIN" else "unknown", boards.distinctBy { it.number to it.plan }, problems.distinct())
    }

    /** Standard dealer and vulnerability for a board number, as printed on duplicate boards. */
    fun dealerOf(n: Int): Seat = Seat.entries[(n - 1).mod(4)]
    fun vulnerableOf(n: Int): String = (n - 1).mod(16).let { listOf("None", "NS", "EW", "All")[(it + it / 4) % 4] }

    /** Writes boards as PBN 2.1. The tags without a value are required by the standard and stay empty. */
    fun write(event: String, date: String, boards: List<Board>): String {
        val clean = event.replace('"', '\'').replace(Regex("[\\r\\n]+"), " ")
        return "% PBN 2.1\r\n% EXPORT\r\n" + boards.joinToString("") { b ->
            val deal = "N:" + Seat.entries.joinToString(" ") { s -> b.hand(s).values.joinToString(".") }
            listOf("Event" to clean, "Site" to "", "Date" to date, "Board" to b.number.replace('"', '\''), "West" to "", "North" to "", "East" to "", "South" to "",
                "Dealer" to b.dealer.name, "Vulnerable" to b.vulnerable, "Deal" to deal, "Scoring" to "", "Declarer" to "", "Contract" to "", "Result" to "")
                .joinToString("") { (k, v) -> "[$k \"$v\"]\r\n" } + "\r\n"
        }
    }

    private fun pbn(text: String, problems: MutableList<String>): List<Board> {
        val out = ArrayList<Board>(); var tags = HashMap<String, String>(); var before = HashMap<String, String>()
        fun flush() {
            val deal = tags["deal"]
            if (deal != null) add(out, problems, tags["board"], tags["dealer"]?.let(::seat), tags["vulnerable"]) { pbnDeal(deal) }
            before = tags; tags = HashMap()
        }
        for (m in Regex("\\[\\s*(\\w+)\\s+\"([^\"]*)\"\\s*]").findAll(text)) {
            val name = m.groupValues[1].lowercase(); if (name in tags) flush()
            val v = m.groupValues[2].trim()
            tags[name] = if (v.startsWith("#")) before[name] ?: "" else v // "#" repeats the previous board's value
        }
        flush(); return out
    }

    /** "N:AKQ.xx.x.x ..." - first hand's seat, then hands clockwise, suits spades to clubs. "-" is an unknown hand. */
    private fun pbnDeal(s: String): Map<Card, Seat> {
        val first = seat(s.substringBefore(':')) ?: error("no first seat")
        val hands = s.substringAfter(':').trim().split(Regex("\\s+"))
        require(hands.size == 4) { "${hands.size} hands instead of 4" }
        return complete(hands.mapIndexed { i, h ->
            Seat.entries[(first.ordinal + i) % 4] to if (h == "-") emptyList() else {
                val suits = h.split('.'); require(suits.size == 4) { "a hand without four suits" }
                suits.flatMapIndexed { k, r -> cards(Suit.entries[k], r) }
            }
        })
    }

    private fun lin(text: String, problems: MutableList<String>): List<Board> {
        val out = ArrayList<Board>(); val t = text.split('|')
        var number: String? = null; var next: String? = null; var md: String? = null; var vul: String? = null
        fun flush() {
            md?.let { d ->
                add(out, problems, number, "SWNE".getOrNull((d.firstOrNull()?.digitToIntOrNull() ?: 0) - 1)?.let { seat("$it") }, vul) { linDeal(d) }
            }
            md = null; vul = null; number = null
        }
        for (i in 0 until t.size - 1 step 2) {
            val v = t[i + 1].trim()
            when (t[i].trim().lowercase()) {
                "qx" -> { flush(); next = v.trimStart('o', 'c', 'O', 'C').substringBefore(',') }
                "md" -> { flush(); md = v; number = next; next = null }
                "sv" -> vul = when (v.lowercase()) { "n" -> "NS"; "e" -> "EW"; "b" -> "All"; "o", "0", "-" -> "None"; else -> null }
                "ah" -> Regex("Board\\s+(\\d+)", RegexOption.IGNORE_CASE).find(v)?.let { if (md != null) number = it.groupValues[1] else next = it.groupValues[1] }
            }
        }
        flush(); return out
    }

    /** "3SAKHQ..,S..,S.." - dealer digit, then South, West, North and often no East. */
    private fun linDeal(s: String): Map<Card, Seat> {
        val hands = s.drop(1).split(','); val order = listOf(Seat.S, Seat.W, Seat.N, Seat.E)
        return complete(order.mapIndexed { i, seat ->
            var suit: Suit? = null
            seat to (hands.getOrNull(i) ?: "").uppercase().replace("10", "T").filter { !it.isWhitespace() }.mapNotNull { ch ->
                val s2 = Suit.entries.firstOrNull { it.code == ch }
                if (s2 != null) { suit = s2; null } else cards(suit ?: error("a card before its suit"), "$ch").single()
            }
        })
    }

    private fun cards(suit: Suit, ranks: String): List<Card> = ranks.uppercase().replace("10", "T").filter { it != '-' }.map { r ->
        Card.DECK.firstOrNull { it.suit == suit && it.rank == r } ?: error("unknown card \"$r\"")
    }

    /** Checks the deal and works out a single missing hand. */
    private fun complete(hands: List<Pair<Seat, List<Card>>>): Map<Card, Seat> {
        val plan = LinkedHashMap<Card, Seat>()
        for ((s, cs) in hands) for (c in cs) require(plan.put(c, s) == null) { "${c.label} appears twice" }
        val empty = hands.filter { it.second.isEmpty() }
        if (empty.size == 1) (Card.DECK - plan.keys).forEach { plan[it] = empty[0].first }
        for (s in Seat.entries) { val n = plan.values.count { it == s }; require(n == 13) { "${s.word} has $n cards" } }
        return plan
    }

    private fun add(out: MutableList<Board>, problems: MutableList<String>, number: String?, dealer: Seat?, vul: String?, deal: () -> Map<Card, Seat>) {
        val name = number?.takeIf { it.isNotBlank() && it != "?" } ?: "${out.size + 1}"
        try {
            val n = name.toIntOrNull()
            val v = when (vul?.lowercase()) {
                "none", "love", "-", "o" -> "None"; "ns", "n-s" -> "NS"; "ew", "e-w" -> "EW"; "all", "both", "b" -> "All"
                else -> n?.let(::vulnerableOf) ?: "?"
            }
            out += Board(name, dealer ?: n?.let(::dealerOf) ?: Seat.N, v, deal())
        } catch (e: RuntimeException) { problems += "Board $name: ${e.message}" }
    }

    private fun seat(s: String) = s.trim().firstOrNull()?.uppercaseChar()?.let { c -> Seat.entries.firstOrNull { it.name[0] == c } }
}
