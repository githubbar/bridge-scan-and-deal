package com.leykin.cardscan

import android.content.Context

/** The few choices the app remembers. */
class Prefs(c: Context) {
    private val p = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun flag(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun set(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()

    var voice get() = flag("voice", true); set(v) = set("voice", v)
    /** Show card names while dealing. Off, so that the dealer does not learn the hands. */
    var showCards get() = flag("showCards", false); set(v) = set("showCards", v)
    /** The owner's Bridge2Math pack, which has a backup model for covered corners. */
    var ownDeck get() = flag("ownDeck", false); set(v) = set("ownDeck", v)
    var frontForFans get() = flag("frontForFans", true); set(v) = set("frontForFans", v)
    /** When recording a pack: true sends each card to a random seat, false deals round the table. */
    var randomSeats get() = flag("randomSeats", false); set(v) = set("randomSeats", v)
    /** The person dealing, at the bottom edge of the phone. South gives the usual diagram. */
    var sitting: Seat
        get() = p.getString("sitting", null)?.let { s -> Seat.entries.firstOrNull { it.name == s } } ?: Seat.S
        set(v) = p.edit().putString("sitting", v.name).apply()
}
