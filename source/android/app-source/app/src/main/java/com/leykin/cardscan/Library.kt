package com.leykin.cardscan

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A named list of boards: an opened file, or boards read from real cards. */
class BoardSet(val id: String, var name: String, val boards: MutableList<Board>) {
    val dealtCount get() = boards.count { it.dealt }
    val summary get() = "${boards.size} board${if (boards.size == 1) "" else "s"}" + when (dealtCount) {
        0 -> ""; boards.size -> ", all dealt"; else -> ", $dealtCount dealt"
    }
    /** The number for a board added at the end. */
    val nextNumber get() = (boards.mapNotNull { it.number.toIntOrNull() }.maxOrNull() ?: 0) + 1
    /** The first board not dealt yet, looking onwards from [after] and then from the start. */
    fun nextToDeal(after: Int = -1): Int? =
        (boards.indices.drop(after + 1) + boards.indices.take(after + 1)).firstOrNull { !boards[it].dealt }
}

/** Keeps every board set as a PBN file in the app's own storage. */
class Library(private val dir: File) {
    class Imported(val set: BoardSet?, val alreadyHere: Boolean, val problems: List<String>, val format: String)

    init { dir.mkdirs() }

    fun list(): List<BoardSet> = (dir.listFiles { f -> f.name.endsWith(PBN) } ?: emptyArray())
        .map { it.name.removeSuffix(PBN) }.sortedDescending().mapNotNull { load(it) }

    fun load(id: String): BoardSet? {
        val f = File(dir, id + PBN); if (id.isEmpty() || !f.exists()) return null
        val info = File(dir, id + INFO).takeIf { it.exists() }?.readLines() ?: emptyList()
        val boards = BoardFile.parse(f.readText()).boards.toMutableList()
        info.getOrNull(1)?.split(' ')?.mapNotNull { it.toIntOrNull() }?.forEach { boards.getOrNull(it)?.dealt = true }
        return BoardSet(id, info.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "Boards", boards)
    }

    fun save(s: BoardSet) {
        replace(File(dir, s.id + PBN), BoardFile.write(s.name, today("yyyy.MM.dd"), s.boards))
        replace(File(dir, s.id + INFO), s.name.replace('\n', ' ') + "\n" + s.boards.indices.filter { s.boards[it].dealt }.joinToString(" ") + "\n")
    }

    /** Never leaves a half-written file behind. */
    private fun replace(f: File, content: String) {
        val t = File(f.path + ".new"); t.writeText(content); if (!t.renameTo(f)) { f.writeText(content); t.delete() }
    }

    fun create(name: String, boards: List<Board> = emptyList()): BoardSet {
        var stamp = System.currentTimeMillis()
        while (File(dir, "$stamp$PBN").exists()) stamp++
        return BoardSet("$stamp", name, boards.toMutableList()).also { save(it) }
    }

    fun delete(id: String) { File(dir, id + PBN).delete(); File(dir, id + INFO).delete() }

    /** Reads a PBN or LIN file into a new set. A file that is already here is opened again instead of being copied. */
    fun import(fileName: String, content: String): Imported {
        val r = BoardFile.parse(content)
        if (r.boards.isEmpty()) return Imported(null, false, r.problems, r.format)
        val same = list().firstOrNull { s -> s.boards.size == r.boards.size && s.boards.indices.all { s.boards[it].sameDeal(r.boards[it]) } }
        if (same != null) return Imported(same, true, r.problems, r.format)
        val name = fileName.replace(Regex("\\.(pbn|lin|txt)$", RegexOption.IGNORE_CASE), "").trim().ifEmpty { "Opened file" }
        return Imported(create(name, r.boards), false, r.problems, r.format)
    }

    /** Adds a deal read from real cards to set [id], or to today's own set when [id] is empty. Returns the set and the new board's place in it. */
    fun add(id: String, log: HandLog): Pair<BoardSet, Int> {
        val s = load(id) ?: ("My boards, " + today("d MMM yyyy")).let { n -> list().firstOrNull { it.name == n } ?: create(n) }
        s.boards += log.toBoard(s.nextNumber); save(s)
        return s to s.boards.size - 1
    }

    companion object {
        private const val PBN = ".pbn"
        private const val INFO = ".info"
        fun of(c: Context) = Library(File(c.filesDir, "library"))
        fun today(pattern: String) = SimpleDateFormat(pattern, Locale.US).format(Date())
        /** A name every file system accepts. */
        fun fileName(s: BoardSet) = s.name.replace(Regex("[^\\p{L}\\p{N} ._-]"), " ").replace(Regex("\\s+"), " ").trim().take(60).ifEmpty { "Boards" } + PBN
    }
}
