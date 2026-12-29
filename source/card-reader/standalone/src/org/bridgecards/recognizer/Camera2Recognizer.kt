package org.bridgecards.recognizer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import kotlin.math.abs

/**
 * Same job as CardRecognizer in the Gradle project, using only what is built into Android.
 * Needs the CAMERA permission before [start]. Callbacks arrive on the main thread. Frames are never stored.
 */
class Camera2Recognizer(private val context: Context, private val listener: Listener, eachCardOnce: Boolean = false) {
    interface Listener {
        fun onCard(card: Card)
        fun onHint(hint: Hint)
        fun onError(error: Throwable)
    }

    private val main = Handler(Looper.getMainLooper())
    private val tracker = CardTracker(eachCardOnce)
    private var run: Run? = null

    fun start() { if (run == null) run = Run().also { it.begin() } }
    fun stop() { run?.end(); run = null }
    fun reset() = synchronized(tracker) { tracker.reset() }
    fun forget(card: Card) = synchronized(tracker) { tracker.forget(card) }

    /** One camera run. Everything except [begin] and [end] happens on its own thread. */
    private inner class Run {
        private val thread = HandlerThread("cards").apply { start() }
        private val handler = Handler(thread.looper)
        @Volatile private var alive = true
        private var device: CameraDevice? = null
        private var session: CameraCaptureSession? = null
        private var images: ImageReader? = null
        private var request: CaptureRequest.Builder? = null
        private var reader: CardReader? = null
        private var pixels = ByteArray(0)
        private var active = Rect()
        private var canMeterAe = false
        private var canMeterAf = false
        private var meteredAt = 0L
        private var metered = false
        private var lastHint: Hint? = null
        private var opening = false      // the system still owes us a camera callback

        fun begin() { handler.post { guard { open() } } }

        fun end() {
            alive = false
            handler.post {
                try { session?.close(); device?.close(); images?.close() } catch (e: Exception) { Log.w(TAG, "closing", e) }
                session = null; device = null; images = null; reader = null
                if (!opening) thread.quitSafely()      // otherwise wait, so that a late camera still gets closed
            }
        }

        @SuppressLint("MissingPermission")
        private fun open() {
            if (!alive) return
            reader = CardReader(NativeCornerModels(asset("detector.bin"), asset("classifier.bin")))
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            } ?: throw IllegalStateException("no front camera")
            val info = manager.getCameraCharacteristics(id)
            active = info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: Rect()
            canMeterAe = (info.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0) > 0
            canMeterAf = (info.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0) > 0
            val sizes = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(ImageFormat.YUV_420_888)
            val size = pick(sizes)
            val ir = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 3)
            images = ir
            ir.setOnImageAvailableListener({ r ->
                val image = if (alive) r.acquireLatestImage() else null
                if (image != null) try { guard { analyze(image) } } finally { image.close() }
            }, handler)
            val af = info.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
            val continuous = CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            opening = true
            try { manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (!arrived(camera)) return
                    device = camera
                    guard {
                        val b = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                        b.addTarget(ir.surface)
                        if (af.any { it == continuous }) b.set(CaptureRequest.CONTROL_AF_MODE, continuous)
                        request = b
                        connect(camera, ir)
                    }
                }
                override fun onDisconnected(camera: CameraDevice) = lost(camera, "camera taken by another app")
                override fun onError(camera: CameraDevice, error: Int) = lost(camera, "camera error $error")
            }, handler) } catch (e: Exception) { opening = false; throw e }
        }

        /** Called first in every camera callback. False if the run is already over; the camera is then closed. */
        private fun arrived(camera: CameraDevice): Boolean {
            opening = false
            if (alive) return true
            camera.close(); thread.quitSafely()
            return false
        }

        private fun lost(camera: CameraDevice, why: String) {
            if (!arrived(camera)) return
            camera.close(); device = null; session = null
            fail(IllegalStateException(why))
        }

        @Suppress("DEPRECATION")
        private fun connect(camera: CameraDevice, ir: ImageReader) {
            camera.createCaptureSession(listOf(ir.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) { if (alive) { session = s; guard { repeat() } } }
                override fun onConfigureFailed(s: CameraCaptureSession) = fail(IllegalStateException("camera setup failed"))
            }, handler)
        }

        private fun repeat() { session?.setRepeatingRequest(request!!.build(), null, handler) }

        /** 4:3 (the whole sensor, so the widest view), as close to 1280 x 960 as the camera offers. */
        private fun pick(sizes: Array<Size>): Size {
            val full = sizes.filter { abs(it.width * 3 - it.height * 4) <= 16 && it.width >= 960 }
            return (full.ifEmpty { sizes.toList() }).minByOrNull { abs(it.width - 1280) }!!
        }

        private fun analyze(image: Image) {
            val w = image.width; val h = image.height
            if (pixels.size != w * h * 4) pixels = ByteArray(w * h * 4)
            val (y, u, v) = image.planes
            NativeCornerModels.yuv(y.buffer, y.rowStride, u.buffer, v.buffer, u.rowStride, u.pixelStride, w, h, pixels)
            val readings = reader!!.read(Frame(pixels, w, h, w * 4))
            val (card, hint) = synchronized(tracker) { tracker.update(readings, SystemClock.elapsedRealtime()) to tracker.hint }
            if (card != null) tell { listener.onCard(card) }
            if (hint != lastHint) { lastHint = hint; tell { listener.onHint(hint) } }
            meter(readings.maxByOrNull { it.confidence }?.corner, w, h)
        }

        /** The ceiling light is behind the card, so expose and focus for the index, not for the whole picture. */
        private fun meter(c: Corner?, w: Int, h: Int) {
            val now = SystemClock.elapsedRealtime()
            val b = request ?: return
            if (active.isEmpty || !(canMeterAe || canMeterAf)) return
            if (c == null) {
                if (metered && now - meteredAt > 3000) {      // card gone: back to the camera's default
                    metered = false
                    if (canMeterAe) b.set(CaptureRequest.CONTROL_AE_REGIONS, null)
                    if (canMeterAf) b.set(CaptureRequest.CONTROL_AF_REGIONS, null)
                    repeat()
                }
                return
            }
            if (now - meteredAt < 1000) return
            meteredAt = now; metered = true
            // The frame is a centred crop of the sensor's active area.
            val k = minOf(active.width() / w.toFloat(), active.height() / h.toFloat())
            val r = (c.height * k).toInt().coerceAtLeast(40)
            val x = (active.width() / 2f + (c.x - w / 2f) * k).toInt()
            val y = (active.height() / 2f + (c.y - h / 2f) * k).toInt()
            val left = (x - r / 2).coerceIn(0, active.width() - r - 1); val top = (y - r / 2).coerceIn(0, active.height() - r - 1)
            val area = arrayOf(MeteringRectangle(left, top, r, r, MeteringRectangle.METERING_WEIGHT_MAX))
            if (canMeterAe) b.set(CaptureRequest.CONTROL_AE_REGIONS, area)
            if (canMeterAf) b.set(CaptureRequest.CONTROL_AF_REGIONS, area)
            repeat()
        }

        private inline fun guard(block: () -> Unit) { try { block() } catch (e: Exception) { if (alive) fail(e) } }
        private fun fail(e: Throwable) { Log.e(TAG, "card recognition", e); tell { listener.onError(e) } }
        private fun tell(block: () -> Unit) { main.post { if (alive) block() } }
        private fun asset(name: String) = context.assets.open(name).use { it.readBytes() }
    }

    private companion object { const val TAG = "CardRecognizer" }
}
