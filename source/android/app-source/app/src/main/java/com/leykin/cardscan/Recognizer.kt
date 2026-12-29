package com.leykin.cardscan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Finds the screen-lit card in an upright BGR frame, straightens it, and names it.
 * Mirrors the Python used in training (common.seg, rect.rectcrop); keep the two in step.
 * Not thread safe: use from one thread.
 */
class Recognizer(model: ByteArray, private val labels: List<String>) : AutoCloseable {
    class Result(val code: String, val confidence: Float, val crop: Mat)

    private val env = OrtEnvironment.getEnvironment()
    private val session = env.createSession(model, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })
    private var empty: FloatArray? = null

    /** Learns the view with no card in it. */
    fun learnEmpty(frame: Mat) { empty = grid(frame) }
    val hasEmptyView get() = empty != null

    /** Null when the view matches the empty view or nothing card-like is found. */
    fun recognize(input: Mat): Result? {
        val g = grid(input)
        empty?.let { e ->
            if (changed(e, g) < GATE) {
                for (i in e.indices) e[i] += .05f * (g[i] - e[i]) // follow slow lighting drift
                return null
            }
        }
        var frame = input
        if (min(input.cols(), input.rows()) != 1200) { // size thresholds assume 1200-pixel-wide frames
            val k = 1200.0 / min(input.cols(), input.rows())
            frame = Mat(); Imgproc.resize(input, frame, Size(), k, k, if (k < 1) Imgproc.INTER_AREA else Imgproc.INTER_LINEAR)
        }
        try {
            val mask = findCard(frame) ?: return null
            val crop = straighten(frame, mask).also { mask.release() } ?: return null
            val p = classify(crop)
            val k = p.indices.maxBy { p[it] }
            return Result(labels[k], p[k], crop)
        } finally { if (frame !== input) frame.release() }
    }

    private fun grid(f: Mat): FloatArray {
        val s = Mat(); Imgproc.resize(f, s, Size(36.0, 48.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val b = ByteArray(36 * 48 * 3); s.get(0, 0, b); s.release()
        return FloatArray(36 * 48) {
            .114f * (b[3 * it].toInt() and 255) + .587f * (b[3 * it + 1].toInt() and 255) + .299f * (b[3 * it + 2].toInt() and 255)
        }
    }

    private fun changed(base: FloatArray, now: FloatArray): Double {
        val r = FloatArray(base.size) { (now[it] + 8) / (base[it] + 8) }
        val m = r.sortedArray()[r.size / 2]
        return r.count { abs(ln(it / m)) > .35f }.toDouble() / r.size
    }

    /** Card mask at quarter scale: brighter and cooler (lit by the screen) than the room. */
    private fun findCard(f: Mat): Mat? {
        val s = Mat(); Imgproc.resize(f, s, Size(), .25, .25, Imgproc.INTER_AREA)
        val w = s.cols(); val h = s.rows(); val n = w * h
        val px = ByteArray(n * 3); s.get(0, 0, px); s.release()
        val cool = FloatArray(n); val green = FloatArray(n); val lum = FloatArray(n)
        val hc = LogHistogram(); val hg = LogHistogram(); val hl = LogHistogram()
        for (i in 0 until n) {
            val b = (px[3 * i].toInt() and 255) + 4f; val g = (px[3 * i + 1].toInt() and 255) + 4f
            val r = (px[3 * i + 2].toInt() and 255) + 4f
            cool[i] = b / r; green[i] = g / r; lum[i] = max(b, max(g, r)); hl.add(lum[i])
            if (lum[i] > 40) { hc.add(cool[i]); hg.add(green[i]) }
        }
        if (hc.count < 500) return null
        val a = hc.percentile(.12); val b = hc.percentile(.97); val ga = hg.percentile(.12); val gb = hg.percentile(.97)
        val tc = max(sqrt(a * b), a * 1.35); val tg = max(ga.pow(.6) * gb.pow(.4), ga * 1.06)
        val tl = max(34.0, .22 * hl.percentile(.97))
        val out = ByteArray(n) { if (cool[it] > tc && green[it] > tg && lum[it] > tl) 1 else 0 }
        val m = Mat(h, w, CvType.CV_8U); m.put(0, 0, out)
        val k3 = Mat.ones(3, 3, CvType.CV_8U); Imgproc.morphologyEx(m, m, Imgproc.MORPH_OPEN, k3); k3.release()
        val lab = Mat(); val st = Mat(); val ct = Mat()
        val count = Imgproc.connectedComponentsWithStats(m, lab, st, ct, 4)
        val best = (1 until count).maxByOrNull { st.get(it, Imgproc.CC_STAT_AREA)[0] }
        val area = best?.let { st.get(it, Imgproc.CC_STAT_AREA)[0] } ?: 0.0
        if (best != null && area >= 1200) Core.compare(lab, Scalar(best.toDouble()), m, Core.CMP_EQ)
        lab.release(); st.release(); ct.release()
        if (best == null || area < 1200) { m.release(); return null }
        val c = largestContour(m) ?: run { m.release(); return null }
        m.setTo(Scalar(0.0)); Imgproc.drawContours(m, listOf(c), -1, Scalar(1.0), -1); c.release()
        return m
    }

    private fun largestContour(m: Mat): MatOfPoint? {
        val cs = ArrayList<MatOfPoint>(); val hier = Mat()
        Imgproc.findContours(m, cs, hier, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_NONE); hier.release()
        val best = cs.maxByOrNull { Imgproc.contourArea(it) }
        cs.forEach { if (it !== best) it.release() }
        return best
    }

    /** Turns the card upright, blanks everything off the card, and scales its white to 200. */
    private fun straighten(f: Mat, mask: Mat): Mat? {
        val el = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(11.0, 11.0)); val opened = Mat()
        Imgproc.morphologyEx(mask, opened, Imgproc.MORPH_OPEN, el); el.release()
        val contour = largestContour(opened) ?: largestContour(mask); opened.release()
        contour ?: return null
        val idx = MatOfInt(); Imgproc.convexHull(contour, idx)
        val pts = contour.toArray(); val hull = idx.toArray().map { pts[it] }; idx.release(); contour.release()
        val hf = MatOfPoint2f(*hull.toTypedArray()); val rr = Imgproc.minAreaRect(hf); hf.release()
        var w0 = rr.size.width; var h0 = rr.size.height; var ang = rr.angle
        if (w0 > h0) { val t = w0; w0 = h0; h0 = t; ang += 90 }
        if (ang > 90) ang -= 180
        if (w0 < 12) return null
        val k = min(W / (w0 * 1.06), H / (h0 * 1.06)); val t = Math.toRadians(ang)
        val c = cos(t) * k; val s = sin(t) * k; val cx = rr.center.x; val cy = rr.center.y
        val tx = W / 2.0 - c * cx - s * cy; val ty = H / 2.0 + s * cx - c * cy
        // Work on just the card's part of the full-size frame.
        val m = 24
        val x0 = max(0, (hull.minOf { it.x } * 4).toInt() - m); val y0 = max(0, (hull.minOf { it.y } * 4).toInt() - m)
        val x1 = min(f.cols(), (hull.maxOf { it.x } * 4).toInt() + m); val y1 = min(f.rows(), (hull.maxOf { it.y } * 4).toInt() + m)
        val roi = f.submat(Rect(x0, y0, x1 - x0, y1 - y0))
        val c4 = c / 4; val s4 = s / 4
        val a4 = affine(c4, s4, tx - (c4 + s4) * 1.5 + c4 * x0 + s4 * y0, -s4, c4, ty - (c4 - s4) * 1.5 - s4 * x0 + c4 * y0)
        val im = Mat(); val size = Size(W.toDouble(), H.toDouble())
        if (k / 4 > .6) Imgproc.warpAffine(roi, im, a4, size) else {
            val soft = Mat(); Imgproc.GaussianBlur(roi, soft, Size(0.0, 0.0), 1.4 / k)
            Imgproc.warpAffine(soft, im, a4, size); soft.release()
        }
        roi.release(); a4.release()
        val a1 = affine(c, s, tx, -s, c, ty); val wm = Mat(); Imgproc.warpAffine(mask, wm, a1, size); a1.release()
        val keep = Mat.zeros(H, W, CvType.CV_8U)
        val poly = MatOfPoint(*hull.map { Point(Math.rint(c * it.x + s * it.y + tx), Math.rint(-s * it.x + c * it.y + ty)) }.toTypedArray())
        Imgproc.fillConvexPoly(keep, poly, Scalar(1.0)); poly.release()
        val k5 = Mat.ones(5, 5, CvType.CV_8U); Imgproc.dilate(keep, keep, k5); k5.release()
        val p = ByteArray(W * H * 3); im.get(0, 0, p); val mb = ByteArray(W * H); wm.get(0, 0, mb)
        val kb = ByteArray(W * H); keep.get(0, 0, kb); wm.release(); keep.release()
        val inside = mb.count { it.toInt() != 0 }
        if (inside < 200) { im.release(); return null }
        for (ch in 0..2) {
            val hist = IntArray(256); for (i in mb.indices) if (mb[i].toInt() != 0) hist[p[3 * i + ch].toInt() and 255]++
            val white = percentile(hist, inside, .85) + 1
            for (i in kb.indices) p[3 * i + ch] =
                if (kb[i].toInt() == 0) 0 else min(255.0, (p[3 * i + ch].toInt() and 255) / white * 200).toInt().toByte()
        }
        im.put(0, 0, p)
        return im
    }

    private fun affine(vararg v: Double) = Mat(2, 3, CvType.CV_64F).also { it.put(0, 0, *v) }

    private fun percentile(hist: IntArray, n: Int, q: Double): Double {
        val pos = q * (n - 1); val lo = pos.toInt()
        fun at(rank: Int): Int { var c = 0; for (v in hist.indices) { c += hist[v]; if (c > rank) return v }; return 255 }
        val a = at(lo); val b = at(min(lo + 1, n - 1))
        return a + (pos - lo) * (b - a)
    }

    private val inputBuffer = FloatArray(3 * W * H)
    private fun classify(crop: Mat): FloatArray {
        val p = ByteArray(W * H * 3); crop.get(0, 0, p); val n = W * H
        for (i in 0 until n) for (c in 0..2) inputBuffer[c * n + i] = (p[3 * i + c].toInt() and 255) / 100f - 1.2f
        OnnxTensor.createTensor(env, FloatBuffer.wrap(inputBuffer), longArrayOf(1, 3, H.toLong(), W.toLong())).use { x ->
            session.run(mapOf("x" to x)).use { r ->
                @Suppress("UNCHECKED_CAST") return (r[0].value as Array<FloatArray>)[0].copyOf()
            }
        }
    }

    override fun close() { session.close() }

    /** Percentiles of positive values without sorting; bins are 0.1% wide. */
    private class LogHistogram {
        private val bins = IntArray(16384); var count = 0; private set
        fun add(v: Float) { bins[((ln(v) + 6) * 1000).toInt().coerceIn(0, bins.size - 1)]++; count++ }
        fun percentile(q: Double): Double {
            val target = q * (count - 1); var c = 0
            for (i in bins.indices) { c += bins[i]; if (c > target) return Math.exp((i + .5) / 1000 - 6) }
            return Double.MAX_VALUE
        }
    }

    companion object {
        const val W = 128
        const val H = 200
        private const val GATE = .045
    }
}
