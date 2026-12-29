package com.leykin.cardscan

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Random

class LibraryTest {
    private val dir = File.createTempFile("library", "").apply { delete() }
    private val lib = Library(dir)
    private fun deal(seed: Long) = HandLog(Seat.S, Card.DECK.toMutableList(), HandLog.randomPlan(Random(seed)))
    private fun file(vararg seeds: Long) = BoardFile.write("Test", "2026.12.27", seeds.mapIndexed { i, s -> deal(s).toBoard(i + 1) })

    @Test fun openedFileIsKeptWithItsMarks() {
        val s = lib.import("Tuesday club.pbn", file(1, 2, 3)).set!!
        assertEquals("Tuesday club", s.name); assertEquals("3 boards", s.summary); assertEquals(0, s.nextToDeal())
        s.boards[0].dealt = true; s.boards[2].dealt = true; lib.save(s)
        val again = Library(dir).load(s.id)!!
        assertEquals(listOf(true, false, true), again.boards.map { it.dealt }); assertEquals("3 boards, 2 dealt", again.summary)
        assertEquals(1, again.nextToDeal(2)); assertEquals(deal(2).plan, again.boards[1].plan)
        again.boards[1].dealt = true; assertNull(again.nextToDeal()); assertEquals("3 boards, all dealt", again.summary)
    }
    @Test fun sameFileIsNotCopied() {
        val a = lib.import("a.pbn", file(1, 2)); val b = lib.import("b.PBN", file(1, 2)); val c = lib.import("c.pbn", file(1, 3))
        assertFalse(a.alreadyHere); assertTrue(b.alreadyHere); assertEquals(a.set!!.id, b.set!!.id); assertEquals(2, lib.list().size); assertFalse(c.alreadyHere)
    }
    @Test fun badFileAddsNothing() { assertNull(lib.import("x.pdf", "%PDF-1.4").set); assertEquals(0, lib.list().size) }
    @Test fun readCardsBecomeNumberedBoards() {
        val (s, at) = lib.add("", deal(5)); assertEquals(0, at); assertEquals("1", s.boards[0].number)
        val (t, at2) = lib.add("", deal(6)); assertEquals(s.id, t.id); assertEquals(1, at2); assertEquals("2", t.boards[1].number)
        assertEquals(Seat.E, t.boards[1].dealer); assertEquals("NS", t.boards[1].vulnerable)
        val f = lib.import("Pairs.pbn", file(1, 2)).set!!; val (u, at3) = lib.add(f.id, deal(7)); assertEquals(f.id, u.id); assertEquals("3", u.boards[at3].number)
        lib.delete(f.id); assertNull(lib.load(f.id)); assertEquals(1, lib.list().size)
    }
    @Test fun fileNamesAreSafe() {
        assertEquals("Club 5 1 A.pbn", Library.fileName(BoardSet("1", "Club 5/1: \"A\"", mutableListOf()))); assertEquals("Boards.pbn", Library.fileName(BoardSet("1", "//", mutableListOf())))
    }
    @Test fun oddNamesSurvive() {
        val s = lib.create("Alex's \"Friday\"\nset", listOf(deal(1).toBoard(1))); assertEquals("Alex's \"Friday\" set", lib.load(s.id)!!.name); assertEquals(1, lib.load(s.id)!!.boards.size)
    }
}
