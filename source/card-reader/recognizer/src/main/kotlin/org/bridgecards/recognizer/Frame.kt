package org.bridgecards.recognizer

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** RGBA_8888 camera frame, in sensor orientation, not mirrored. Rotation does not matter to the models. */
class Frame(val rgba: ByteArray, val width: Int, val height: Int, val rowStride: Int)

/** A located corner index (rank with the suit under it), in frame pixels. [upX],[upY] is the unit vector from suit to rank. */
data class Corner(val x: Float, val y: Float, val upX: Float, val upY: Float, val height: Float, val score: Float)

/** Pixel work shared by the app and the JVM tests. No Android classes here. */
object FrameOps {
    const val DET_W = 384
    const val DET_H = 288
    const val CROP_W = 48
    const val CROP_H = 64
    private const val FILL = 0.75f       // the index fills 75 % of the crop height; must match ml/scene.py
    private const val SS = 3             // supersampling per axis when cropping; must match ml/gen.py

    /** Scale from frame pixels to detector pixels. The frame sits at the top-left; the rest is padded grey. */
    fun detectorScale(f: Frame): Float = min(DET_W / f.width.toFloat(), DET_H / f.height.toFloat())

    /** Area-averaged downscale into interleaved RGB bytes. */
    fun toDetectorInput(f: Frame, out: ByteArray = ByteArray(DET_W * DET_H * 3)): ByteArray {
        val s = detectorScale(f)
        val w = min(DET_W, (f.width * s).roundToInt())
        val h = min(DET_H, (f.height * s).roundToInt())
        if (w < DET_W || h < DET_H) out.fill(128.toByte())
        val x0 = IntArray(w) { floor(it / s + 0.01f).toInt().coerceIn(0, f.width - 1) }
        val x1 = IntArray(w) { ceil((it + 1) / s - 0.01f).toInt().coerceIn(x0[it] + 1, f.width) }
        val src = f.rgba
        for (y in 0 until h) {
            val ya = floor(y / s + 0.01f).toInt().coerceIn(0, f.height - 1)
            val yb = ceil((y + 1) / s - 0.01f).toInt().coerceIn(ya + 1, f.height)
            var o = y * DET_W * 3
            for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0
                for (yy in ya until yb) {
                    var p = yy * f.rowStride + x0[x] * 4
                    for (xx in x0[x] until x1[x]) {
                        r += src[p].toInt() and 255; g += src[p + 1].toInt() and 255; b += src[p + 2].toInt() and 255
                        p += 4
                    }
                }
                val n = (yb - ya) * (x1[x] - x0[x])
                out[o++] = ((r + n / 2) / n).toByte(); out[o++] = ((g + n / 2) / n).toByte(); out[o++] = ((b + n / 2) / n).toByte()
            }
        }
        return out
    }

    /** Cuts out one index, turned upright and scaled to a fixed size, into [out] at [offset] as interleaved RGB. */
    fun cropCorner(f: Frame, c: Corner, out: ByteArray, offset: Int) {
        val a = atan2(c.upX, -c.upY)
        val step = c.height / (CROP_H * FILL)            // frame pixels per crop pixel
        val ux = cos(a) * step; val uy = sin(a) * step    // crop +x in frame space
        val vx = -sin(a) * step; val vy = cos(a) * step   // crop +y in frame space
        var o = offset
        for (cy in 0 until CROP_H) for (cx in 0 until CROP_W) {
            var r = 0f; var g = 0f; var b = 0f
            for (j in 0 until SS) for (i in 0 until SS) {
                val px = cx + (i - (SS - 1) / 2f) / SS - CROP_W / 2f
                val py = cy + (j - (SS - 1) / 2f) / SS - CROP_H / 2f
                val x = (c.x + px * ux + py * vx).coerceIn(0f, f.width - 1f)
                val y = (c.y + px * uy + py * vy).coerceIn(0f, f.height - 1f)
                val xi = min(x.toInt(), max(0, f.width - 2)); val yi = min(y.toInt(), max(0, f.height - 2))
                val fx = x - xi; val fy = y - yi
                val p = yi * f.rowStride + xi * 4; val q = p + f.rowStride
                val w00 = (1 - fx) * (1 - fy); val w10 = fx * (1 - fy); val w01 = (1 - fx) * fy; val w11 = fx * fy
                val s = f.rgba
                r += u(s[p]) * w00 + u(s[p + 4]) * w10 + u(s[q]) * w01 + u(s[q + 4]) * w11
                g += u(s[p + 1]) * w00 + u(s[p + 5]) * w10 + u(s[q + 1]) * w01 + u(s[q + 5]) * w11
                b += u(s[p + 2]) * w00 + u(s[p + 6]) * w10 + u(s[q + 2]) * w01 + u(s[q + 6]) * w11
            }
            val n = SS * SS
            out[o++] = (r / n + .5f).toInt().toByte(); out[o++] = (g / n + .5f).toInt().toByte(); out[o++] = (b / n + .5f).toInt().toByte()
        }
    }

    private fun u(b: Byte): Float = (b.toInt() and 255).toFloat()
}
