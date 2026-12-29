package org.bridgecards.recognizer

import java.nio.ByteBuffer
import kotlin.math.exp

/** Runs the two networks with the small native engine in native/cardnet.c. Use from one thread at a time. */
class NativeCornerModels(detector: ByteArray, classifier: ByteArray) : CornerModels {
    private val detOut = FloatArray(6 * 72 * 96)

    init {
        check(load(0, detector) > 0 && load(1, classifier) > 0) { "damaged model file" }
    }

    override fun detect(rgb: ByteArray): FloatArray {
        check(run(0, rgb, 0, detOut, 0) == 0) { "detector failed" }
        return detOut
    }

    override fun classify(rgb: ByteArray, n: Int): FloatArray {
        val out = FloatArray(n * 18)
        for (i in 0 until n) {
            check(run(1, rgb, i * FrameOps.CROP_W * FrameOps.CROP_H * 3, out, i * 18) == 0) { "classifier failed" }
            softmax(out, i * 18, 14)
            softmax(out, i * 18 + 14, 4)
        }
        return out
    }

    private fun softmax(a: FloatArray, from: Int, n: Int) {
        var top = a[from]
        for (i in from until from + n) top = maxOf(top, a[i])
        var sum = 0f
        for (i in from until from + n) { a[i] = exp(a[i] - top); sum += a[i] }
        for (i in from until from + n) a[i] /= sum
    }

    companion object {
        init { System.loadLibrary("cardnet") }
        @JvmStatic private external fun load(which: Int, data: ByteArray): Int
        @JvmStatic private external fun run(which: Int, rgb: ByteArray, offset: Int, out: FloatArray, outOffset: Int): Int
        /** YUV_420_888 planes (direct buffers) to RGBA. */
        @JvmStatic external fun yuv(y: ByteBuffer, yStride: Int, u: ByteBuffer, v: ByteBuffer, uvStride: Int, uvStep: Int, w: Int, h: Int, rgba: ByteArray)
    }
}
