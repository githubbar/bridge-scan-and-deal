package org.bridgecards.recognizer

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OnnxCornerModels(detector: ByteArray, classifier: ByteArray, threads: Int = 2) : CornerModels, AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(threads) }
    private val det = env.createSession(detector, options)
    private val cls = env.createSession(classifier, options)

    override fun detect(rgb: ByteArray) = run(det, rgb, longArrayOf(1, FrameOps.DET_H.toLong(), FrameOps.DET_W.toLong(), 3))

    override fun classify(rgb: ByteArray, n: Int) =
        run(cls, rgb, longArrayOf(n.toLong(), FrameOps.CROP_H.toLong(), FrameOps.CROP_W.toLong(), 3))

    private fun run(session: OrtSession, bytes: ByteArray, shape: LongArray): FloatArray {
        val direct = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        direct.put(bytes); direct.rewind()
        OnnxTensor.createTensor(env, direct, shape, OnnxJavaType.UINT8).use { input ->
            session.run(mapOf("rgb" to input)).use { result ->
                val buf = (result.get(0) as OnnxTensor).floatBuffer
                return FloatArray(buf.remaining()).also { buf.get(it) }
            }
        }
    }

    override fun close() { det.close(); cls.close(); options.close() }
}
