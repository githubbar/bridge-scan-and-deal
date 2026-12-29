package com.leykin.cardscan

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.opencv.core.CvType
import org.opencv.core.Mat
import java.io.File

/**
 * Replays a recorded deal through the phone's own recognition code.
 * Needs ffmpeg and: REPLAY_VIDEO, REPLAY_TRUTH (codes separated by spaces), optional REPLAY_STEPS (e.g. "1,2,3").
 */
class ReplayTest {
    @Test fun replay() {
        val video = System.getenv("REPLAY_VIDEO"); assumeTrue(video != null)
        nu.pattern.OpenCV.loadLocally()
        val truth = System.getenv("REPLAY_TRUTH").split(" ")
        val assets = File("src/main/assets")
        val w = 1200; val h = 1600; val bytes = ByteArray(w * h * 3); val m = Mat(h, w, CvType.CV_8UC3)
        fun frames(vararg extra: String, use: (Int) -> Unit) {
            val p = ProcessBuilder("ffmpeg", "-v", "error", *extra, "-i", video, "-f", "rawvideo", "-pix_fmt", "bgr24", "-")
                .redirectError(File("/dev/null")).start()
            var i = 0
            java.io.DataInputStream(p.inputStream.buffered(1 shl 20)).use { s ->
                try { while (true) { s.readFully(bytes); m.put(0, 0, bytes); use(i++) } } catch (_: java.io.EOFException) {}
            }
        }
        val last = Mat(); frames("-sseof", "-0.4") { m.copyTo(last) } // ends on an empty view
        val steps = (System.getenv("REPLAY_STEPS") ?: "1").split(",").map { it.toInt() }
        val rec = Recognizer(File(assets, "cards.onnx").readBytes(), File(assets, "labels.txt").readLines())
        rec.learnEmpty(last)
        val cor = CornerReader(File(assets, "corner_detector.onnx").readBytes(), File(assets, "corner_classifier.onnx").readBytes())
        val land = Mat(); val rgba = Mat(); val px = ByteArray(w * h * 4); val whole = System.getenv("REPLAY_OTHER_DECK") == null
        val dec = steps.map { Decoder(false) }; val got = steps.map { ArrayList<String>() }; val other = steps.map { ArrayList<String>() }
        var busy = 0L; var n = 0
        frames { i ->
            org.opencv.core.Core.rotate(m, land, org.opencv.core.Core.ROTATE_90_COUNTERCLOCKWISE)
            org.opencv.imgproc.Imgproc.cvtColor(land, rgba, org.opencv.imgproc.Imgproc.COLOR_BGR2RGBA); rgba.get(0, 0, px)
            val t0 = System.nanoTime(); val seen = cor.read(px, h, w, h * 4)
            val r = if (whole && seen.values.none { it >= .8f }) rec.recognize(m) else null; busy += System.nanoTime() - t0; n++
            steps.forEachIndexed { k, s ->
                if (i % s == 0) for (e in dec[k].submit(i * 1000L / 30, seen, r?.code, r?.confidence ?: 0f)) when (e) {
                    is Decoder.Logged -> if (e.code[0] != 'X') got[k] += e.code // jokers
                    else -> other[k] += "$e@$i"
                }
            }
            r?.crop?.release()
        }
        steps.forEachIndexed { k, s ->
            println("REPLAY ${30 / s} fps: logged ${got[k].size}/${truth.size}, wrong ${got[k] - truth.toSet()}, missed ${truth - got[k].toSet()}, " +
                "order kept ${got[k] == truth.filter { it in got[k] }}, other ${other[k]}")
        }
        println("REPLAY ${busy / n / 1_000_000.0} ms per frame on this computer")
        assertTrue(got[0].all { it in truth })
    }
}
