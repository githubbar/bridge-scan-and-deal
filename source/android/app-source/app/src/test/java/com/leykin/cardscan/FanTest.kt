package com.leykin.cardscan

import org.bridgecards.recognizer.Frame
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Scores pictures of fans. FANS="folder;folder" of 1600x1200 .rgba files named HAND_LOOK_QS-9D-....rgba; several looks at one
 * hand go through [HandCollector] as the app does. FAN_MODELS picks the model pair (default "fan").
 */
class FanTest {
    @Test fun fans() {
        val dirs = System.getenv("FANS"); assumeTrue(dirs != null); val a = File("src/main/assets"); val m = System.getenv("FAN_MODELS") ?: "fan"
        val r = FanReader(File(a, "${m}_detector.onnx").readBytes(), File(a, "${m}_classifier.onnx").readBytes())
        for (dir in dirs!!.split(";")) {
            var hit = 0; var all = 0; var wrong = 0; var pics = 0; var t = 0L; var ok = 0; var badHand = 0; var open = 0; var looks = 0; val miss = HashMap<String, Int>(); val bad = HashMap<String, Int>()
            for ((_, fs) in File(dir).listFiles()!!.sortedBy { it.name }.groupBy { it.name.substringBefore('_') }) {
                val truth = fs[0].nameWithoutExtension.substringAfterLast('_').split('-').toSet(); val c = HandCollector(emptySet()); var hand: List<Card>? = null
                fs.forEachIndexed { i, f ->
                    val px = f.readBytes(); val t0 = System.nanoTime(); val seen = r.read(Frame(px, 1600, 1200, 6400)); t += System.nanoTime() - t0; pics++
                    val got = seen.filterValues { it.confidence >= .8f }; hit += (truth intersect got.keys).size; all += truth.size; wrong += (got.keys - truth).size
                    (truth - got.keys).forEach { miss.merge(it, 1, Int::plus) }; (got.keys - truth).forEach { bad.merge(it, 1, Int::plus) }
                    if (hand == null) { hand = c.submit(i * 250L, got.values.mapNotNull { s -> HandLog.fromModel(s.code)?.let { it to s.confidence } }.toMap()); if (hand != null) looks += i + 1 }
                }
                val h = hand?.map { "${it.rank}${it.suit.code}" }?.toSet()
                when (h) { null -> { open++; println("FANS open ${fs[0].name}: found ${c.found.size}, not found ${truth - c.found.map { "${it.rank}${it.suit.code}" }.toSet()}") }; truth -> ok++; else -> { badHand++; println("FANS WRONG HAND ${fs[0].name}: ${h - truth} for ${truth - h}") } }
            }
            println("FANS $m ${File(dir).name}: single pictures $hit/$all read, $wrong wrong; hands $ok right, $badHand wrong, $open unfinished; ${if (ok > 0) looks / (ok + badHand) else 0} looks, ${t / pics / 1000000} ms; missed ${miss.entries.sortedBy { -it.value }.take(8)}; wrong $bad")
        }
    }
}
