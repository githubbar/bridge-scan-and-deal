package com.leykin.cardscan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import org.bridgecards.recognizer.Frame
import java.util.Locale
import java.util.concurrent.Executors

/** Reads four fanned hands, one after another, with either camera, and keeps them as a board. No card names appear while reading. */
class FanActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { Prefs(this) }
    private val setId by lazy { intent.getStringExtra(SET) ?: "" }
    private val tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 100) } catch (_: RuntimeException) { null }
    private var tts: TextToSpeech? = null

    private lateinit var root: FrameLayout
    private lateinit var setupPane: View
    private lateinit var readPane: View
    private lateinit var start: TextView
    private lateinit var status: TextView
    private lateinit var title: TextView
    private lateinit var count: TextView
    private lateinit var tip: TextView
    private lateinit var totals: TextView
    private lateinit var dots: DotsView
    private lateinit var fill: TextView

    private var cameraReady = false
    private var cameraAsked = false
    private var loaded = false
    private var problem: String? = null
    private var seat = Seat.N
    private var log = HandLog(Seat.N, plan = LinkedHashMap())
    private var active = false
    private var startedAt = 0L
    private var hinted = false

    private var reader: FanReader? = null      // camera thread
    private var pixels = ByteArray(0)          // camera thread
    @Volatile private var front = true
    @Volatile private var collector: HandCollector? = null
    @Volatile private var closed = false

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startCamera() else { problem = "The camera reads the cards. Allow it for this app in Android settings."; showStatus() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 1f } // the screen lights the cards
        volumeControlStream = AudioManager.STREAM_MUSIC; front = prefs.frontForFans
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale.US }
        buildUi()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (active) stop() else finish() }
        })
        worker.execute {
            try { reader = FanReader(asset("fan_detector.onnx"), asset("fan_classifier.onnx")); runOnUiThread { loaded = true; showStatus() } }
            catch (e: Throwable) { runOnUiThread { problem = "Card reading could not start: ${e.message}"; showStatus() } }
        }
        if (!allowed()) askCamera.launch(Manifest.permission.CAMERA)      // otherwise onResume starts it
    }

    private fun allowed() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun asset(name: String) = assets.open(name).use { it.readBytes() }

    // ---- screens ----

    private fun buildUi() {
        start = primary("Start") { begin() }; status = text("", 14f, Look.SOFT).apply { gravity = Gravity.CENTER }
        setupPane = buildSetup(); readPane = buildRead()
        root = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        setContentView(root); statusBarOn(false); pane(setupPane); showStatus()
    }

    private fun pane(v: View) { root.removeAllViews(); root.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); v.requestApplyInsets() }

    private fun buildSetup(): View {
        val col = column()
        col.addView(topBar("Scan hands"), full())
        col.addView(text("The app reads the four hands one by one and keeps them as a new board.", 16f, Look.SOFT), below(2))
        col.addView(steps("Fan out all 13 cards of a hand so that every corner shows.", "Hold the fan in front of the camera so it fills most of the view.",
            "Move it slightly until you hear the beep. The app then asks for the next hand."), below(26))
        col.addView(Space(this), LinearLayout.LayoutParams(1, 0, 1f))
        col.addView(row(choice({ if (front) "Camera: front" else "Camera: back" }) { front = !front; prefs.frontForFans = front; startCamera() },
            choice({ if (prefs.voice) "Voice: on" else "Voice: off" }) { prefs.voice = !prefs.voice }), full())
        col.addView(choice({ "First hand: ${seat.word}" }) { seat = Seat.entries[(seat.ordinal + 1) % 4] }, below(10))
        col.addView(status, below(10)); col.addView(start, below(10))
        return page(col)
    }

    private fun buildRead(): View {
        title = text("", 32f, bold = true).apply { gravity = Gravity.CENTER }
        count = text("", 22f, Look.GREEN, true).apply { gravity = Gravity.CENTER }
        tip = text("", 16f, Look.SOFT).apply { gravity = Gravity.CENTER; minLines = 2 }
        totals = text("", 17f, Look.SOFT).apply { gravity = Gravity.CENTER }
        dots = DotsView(this)
        fill = primary("Fill in the last hand") { fillLast() }.apply { visibility = View.GONE }
        val col = column()
        col.addView(title, full()); col.addView(count, full())
        col.addView(dots, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        col.addView(tip, below(8)); col.addView(totals, below(2)); col.addView(fill, below(8))
        col.addView(row(hold("Hold to restart") { ask() }, hold("Hold to accept") { accept(collector?.found?.take(13) ?: emptyList()) }), below(8))
        col.addView(hold("Hold to stop") { stop() }, below(8))
        col.padForSystemBars(dp(16)); return col
    }

    private fun showStatus() {
        status.text = problem ?: if (!loaded || !cameraReady) "Starting the camera…" else ""
        val ok = problem == null && loaded && cameraReady
        start.isEnabled = ok; start.alpha = if (ok) 1f else .45f
    }

    private fun startCamera() {
        if (!allowed()) return
        cameraReady = false; cameraAsked = true; showStatus()
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (isDestroyed) return@addListener
            try {
                val provider = future.get()
                val res = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(android.util.Size(1600, 1200),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
                val analysis = ImageAnalysis.Builder().setResolutionSelector(res)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build().also { it.setAnalyzer(worker, ::analyze) }
                provider.unbindAll()
                provider.bindToLifecycle(this, if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA, analysis)
                cameraReady = true; problem = null
            } catch (e: Exception) { problem = "The ${if (front) "front" else "back"} camera did not start: ${e.message}"; cameraAsked = false }
            showStatus()
        }, ContextCompat.getMainExecutor(this))
    }

    // ---- reading, main thread ----

    internal fun begin() { log = HandLog(Seat.N, plan = LinkedHashMap()); keepGoing() }

    private fun keepGoing() { active = true; pane(readPane); ask() }

    private fun ask() {
        collector = HandCollector(log.cards.toSet()); startedAt = System.currentTimeMillis(); hinted = false
        title.text = "Show ${seat.word}"; count.text = "0 of 13"; tip.text = "Hold the fan steady, then move it slightly."
        totals.text = Seat.entries.joinToString("     ") { "$it ${log.count(it)}" }
        fill.visibility = if (Seat.entries.count { log.count(it) == 13 } == 3 && log.missing.size == 13) View.VISIBLE else View.GONE
        dots.show(emptyList()); say("Show ${seat.word}")
    }

    private fun say(s: String) { if (prefs.voice) tts?.speak(s, TextToSpeech.QUEUE_ADD, null, s) }

    internal val collectorForTest get() = collector

    /** One picture's result. */
    internal fun onFrame(c: HandCollector, t: Long, seen: Map<Card, Float>, places: List<Pair<Float, Float>>) {
        if (!active || c !== collector) return
        val hand = c.submit(t, seen); val n = c.found.size
        dots.show(places); count.text = "${minOf(n, 13)} of 13"
        val waited = System.currentTimeMillis() - startedAt
        if (c.tooMany) tip.text = "More than 13 cards are in view. Show one hand at a time."
        else if (n in 1..12 && waited > 8000) {
            tip.text = "${13 - n} still hidden. Spread the cards wider, or tilt the fan."
            if (!hinted) { hinted = true; say("$n cards. Spread the fan wider.") }
        }
        if (hand != null) accept(hand)
    }

    private fun accept(hand: List<Card>) {
        if (!active || hand.isEmpty()) return
        hand.forEach { log.plan!![it] = seat; log.cards += it }
        tone?.startTone(ToneGenerator.TONE_PROP_PROMPT); say(if (hand.size == 13) "${seat.word} done." else "${seat.word}, ${hand.size} cards.")
        val next = (1..3).map { Seat.entries[(seat.ordinal + it) % 4] }.firstOrNull { log.count(it) == 0 }
        if (next != null) { seat = next; ask() } else if (log.complete) complete() else byHand()
    }

    private fun fillLast() { collector = null; accept(log.missing) }

    private fun halt() { active = false; collector = null }

    private fun byHand() { halt(); startActivity(HandsActivity.fix(this, log, setId)); finish() }

    private fun stop() {
        halt()
        if (log.cards.isEmpty()) { finish(); return }
        pane(page(outcome("${log.cards.size}", Look.AMBER, "Paused", "${log.cards.size} of 52 cards read. Nothing is saved until every card has a seat.",
            primary("Keep reading") { keepGoing() }, secondary("Enter the rest by hand") { byHand() }, quiet("Stop without saving") { finish() })))
    }

    private fun complete() {
        halt()
        val (set, at) = Library.of(this).add(setId, log)
        pane(finished(set, at, "saved") { primary("Read another board") { startActivity(into(this, set.id)); finish() } })
    }

    override fun onResume() { super.onResume(); if (!cameraAsked && allowed()) startCamera() }

    override fun onDestroy() {
        closed = true
        worker.execute { reader?.close(); reader = null }
        worker.shutdown(); tone?.release()
        tts?.let { t -> android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ t.shutdown() }, 2500) } // let it finish speaking
        super.onDestroy()
    }

    // ---- camera thread ----

    private fun analyze(image: ImageProxy) = image.use {
        val r = reader; val c = collector
        if (closed || r == null || c == null) return@use
        try {
            val plane = image.planes[0]; val buf = plane.buffer; buf.rewind()
            val need = plane.rowStride * image.height
            if (pixels.size < need) pixels = ByteArray(need)
            buf.get(pixels, 0, minOf(need, buf.remaining()))
            val seen = r.read(Frame(pixels, image.width, image.height, plane.rowStride))
            val sure = seen.values.filter { it.confidence >= HandCollector.SURE }
            val cards = sure.mapNotNull { s -> HandLog.fromModel(s.code)?.let { it to s.confidence } }.toMap()
            val rot = image.imageInfo.rotationDegrees; val mirror = front
            val places = sure.map { s ->
                val (x, y) = when (rot) { 90 -> 1 - s.y to s.x; 180 -> 1 - s.x to 1 - s.y; 270 -> s.y to 1 - s.x; else -> s.x to s.y }
                (if (mirror) 1 - x else x) to y
            }
            val t = image.imageInfo.timestamp / 1_000_000
            runOnUiThread { onFrame(c, t, cards, places) }
        } catch (e: Exception) { runOnUiThread { if (active) tip.text = "Card reading stopped: ${e.message}" } }
    }

    companion object {
        private const val SET = "set"
        /** [set] may be empty: the board then goes to today's own set. */
        fun into(c: Context, set: String): Intent = Intent(c, FanActivity::class.java).putExtra(SET, set)
    }
}
