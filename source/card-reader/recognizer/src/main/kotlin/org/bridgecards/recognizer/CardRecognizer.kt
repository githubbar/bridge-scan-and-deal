package org.bridgecards.recognizer

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Front-camera card recognizer. Needs the CAMERA permission before [start]. All callbacks arrive on the main thread.
 * Frames are analysed on the device and never stored.
 */
class CardRecognizer(private val context: Context, private val listener: Listener, eachCardOnce: Boolean = false) {
    interface Listener {
        /** Called once per presented card. */
        fun onCard(card: Card)
        /** Called when the guidance for the person holding the card changes. */
        fun onHint(hint: Hint) {}
        fun onError(error: Throwable) {}
    }

    private val main = Handler(Looper.getMainLooper())
    private val tracker = CardTracker(eachCardOnce)
    private var worker: ExecutorService? = null
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    @Volatile private var camera: Camera? = null
    @Volatile private var running = false

    // used on the worker thread only
    private var models: OnnxCornerModels? = null
    private var reader: CardReader? = null
    private var pixels = ByteArray(0)
    private var lastHint: Hint? = null
    private var lastMeteringAt = 0L

    fun start(owner: LifecycleOwner) {
        if (running) return
        running = true
        val exec = Executors.newSingleThreadExecutor()
        worker = exec
        exec.execute {
            try {
                val m = OnnxCornerModels(asset("corner_detector.onnx"), asset("corner_classifier.onnx"))
                models = m; reader = CardReader(m)
            } catch (e: Throwable) { fail(e) }
        }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (running && worker === exec) try { bind(future.get(), owner, exec) } catch (e: Exception) { fail(e) }
        }, ContextCompat.getMainExecutor(context))
    }

    /** Releases the camera and the models. [start] may be called again. */
    fun stop() {
        if (!running) return
        running = false
        analysis?.let { it.clearAnalyzer(); provider?.unbind(it) }
        analysis = null; camera = null
        worker?.execute { reader = null; models?.close(); models = null; lastHint = null }
        worker?.shutdown(); worker = null
    }

    /** Start a new board: every card may be announced again. */
    fun reset() = synchronized(tracker) { tracker.reset() }

    /** Undo the announcement of [card]. */
    fun forget(card: Card) = synchronized(tracker) { tracker.forget(card) }

    private fun bind(p: ProcessCameraProvider, owner: LifecycleOwner, exec: ExecutorService) {
        provider = p
        val size = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)   // full sensor height = widest view
            .setResolutionStrategy(ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val a = ImageAnalysis.Builder()
            .setResolutionSelector(size)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        a.setAnalyzer(exec) { image -> image.use(::analyze) }
        analysis = a
        val cam = p.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, a)
        camera = cam
    }

    private fun analyze(image: ImageProxy) {
        val r = reader ?: return
        if (!running) return
        try {
            val plane = image.planes[0]
            val buf = plane.buffer
            buf.rewind()
            // the last row may come without its padding, so size by stride and copy what is there
            val need = plane.rowStride * image.height
            if (pixels.size < need) pixels = ByteArray(need)
            buf.get(pixels, 0, minOf(need, buf.remaining()))
            val frame = Frame(pixels, image.width, image.height, plane.rowStride)
            val readings = r.read(frame)
            val (card, hint) = synchronized(tracker) { tracker.update(readings, SystemClock.elapsedRealtime()) to tracker.hint }
            if (card != null) post { listener.onCard(card) }
            if (hint != lastHint) { lastHint = hint; post { listener.onHint(hint) } }
            readings.maxByOrNull { it.confidence }?.let { meterOn(it.corner, frame) }
        } catch (e: Exception) { fail(e) }
    }

    /**
     * The card is lit from behind by the ceiling light, so exposing for the whole picture leaves its face dark.
     * Expose and focus for the index itself instead. Cameras without autofocus only use the exposure part.
     */
    private fun meterOn(c: Corner, f: Frame) {
        val now = SystemClock.elapsedRealtime()
        val cam = camera ?: return
        val a = analysis ?: return
        if (now - lastMeteringAt < 2000) return
        lastMeteringAt = now
        val point = SurfaceOrientedMeteringPointFactory(f.width.toFloat(), f.height.toFloat(), a).createPoint(c.x, c.y, 0.15f)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        main.post { if (running && cam.cameraInfo.isFocusMeteringSupported(action)) cam.cameraControl.startFocusAndMetering(action) }
    }

    private fun post(block: () -> Unit) { main.post { if (running) block() } }
    private fun fail(e: Throwable) { Log.e("CardRecognizer", "recognition failed", e); post { listener.onError(e) } }
    private fun asset(name: String) = context.assets.open(name).use { it.readBytes() }
}
