package com.leykin.cardscan

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.bridgecards.recognizer.OnnxCornerModels
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Loads both corner model pairs on the device and prints how long one pass takes. */
@RunWith(AndroidJUnit4::class)
class ModelSpeedTest {
    @Test fun onePass() {
        val a = InstrumentationRegistry.getInstrumentation().targetContext.assets; fun b(n: String) = a.open(n).use { it.readBytes() }
        for (m in listOf("corner", "fan")) OnnxCornerModels(b("${m}_detector.onnx"), b("${m}_classifier.onnx"), 2).use { o ->
            val t0 = System.nanoTime(); assertEquals(6 * 72 * 96, o.detect(ByteArray(288 * 384 * 3)).size)
            val t1 = System.nanoTime(); assertEquals(3 * 18, o.classify(ByteArray(3 * 64 * 48 * 3), 3).size)
            println("LIVE $m: find ${(t1 - t0) / 1000000} ms, read three ${(System.nanoTime() - t1) / 1000000} ms")
        }
    }
}
