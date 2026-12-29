package com.leykin.cardscan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Reads cards passed over the front camera, one beep for each.
 *  - FILE: deals a board from a set; an arrow shows where each card goes.
 *  - RECORD: deals a shuffled pack and keeps the result as a new board.
 *  - PRACTICE: names any card; nothing is kept.
 * The screen stays white because it lights the cards. Card names stay hidden while dealing unless the settings say otherwise.
 */
class LiveActivity : ComponentActivity() {
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val mode by lazy { intent.getStringExtra(MODE) ?: PRACTICE }
    private val isDeal get() = mode != PRACTICE
    private val prefs by lazy { Prefs(this) }
    private val library by lazy { Library.of(this) }
    private val tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 100) } catch (_: RuntimeException) { null }

    private lateinit var root: FrameLayout
    private lateinit var setupPane: View
    private lateinit var dealPane: View
    private lateinit var start: TextView
    private lateinit var status: TextView
    private lateinit var cardView: TextView
    private lateinit var farArrow: ArrowView     // across, left, right
    private lateinit var nearArrow: ArrowView    // to the dealer
    private lateinit var detail: TextView
    private lateinit var recent: TextView
    private var camera: androidx.camera.core.Camera? = null
    private var setId = ""
    private var index = -1
    private var board: Board? = null
    private var log = HandLog(Seat.S)
    private var tts: TextToSpeech? = null
    private var cameraAsked = false
    private val lastCardDealt = Runnable { complete() }
    private var active = false       // the dealing screen is showing
    private var loaded = false
    private var problem: String? = null
    @Volatile private var exposureNs = -1L
    @Volatile private var iso = -1

    // Camera thread only, except the volatile flags.
    private var recognizer: Recognizer? = null
    private var corners: CornerReader? = null
    private var decoder = Decoder(false)
    private var pixels = ByteArray(0)
    private var ownDeck = false
    @Volatile private var learn = false
    @Volatile private var reading = false
    @Volatile private var closed = false

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startCamera() else { problem = "The camera reads the cards. Allow it for this app in Android settings."; showStatus() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 1f } // the screen lights the card
        volumeControlStream = AudioManager.STREAM_MUSIC
        setId = intent.getStringExtra(SET) ?: ""; index = intent.getIntExtra(BOARD, -1); ownDeck = prefs.ownDeck
        if (mode == FILE) board = library.load(setId)?.boards?.getOrNull(index) ?: run { finish(); return }
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) { tts?.language = Locale.US; tts?.setSpeechRate(1.3f) } }
        buildUi()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (active) stop() else finish() }
        })
        worker.execute {
            try {
                corners = CornerReader(asset("corner_detector.onnx"), asset("corner_classifier.onnx"))
                if (ownDeck) {
                    check(OpenCVLoader.initLocal()) { "OpenCV did not load" }
                    recognizer = Recognizer(asset("cards.onnx"), assets.open("labels.txt").bufferedReader().use { it.readLines() })
                }
                runOnUiThread { loaded = true; showStatus() }
            } catch (e: Throwable) { runOnUiThread { problem = "Card reading could not start: ${e.message}"; showStatus() } }
        }
        if (!allowed()) askCamera.launch(Manifest.permission.CAMERA)      // otherwise onResume starts it
    }

    private fun allowed() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    private fun asset(name: String) = assets.open(name).use { it.readBytes() }

    // ---- screens ----

    private fun buildUi() {
        start = primary("Start") { begin() }; status = text("", 14f, Look.SOFT).apply { gravity = Gravity.CENTER }
        setupPane = buildSetup(); dealPane = buildDeal()
        root = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        setContentView(root); statusBarOn(false); pane(setupPane); showStatus()
    }

    private fun pane(v: View) { root.removeAllViews(); root.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); v.requestApplyInsets() }

    private fun buildSetup(): View {
        val col = column(); val b = board
        col.addView(topBar(when (mode) { FILE -> "Deal ${b!!.title}"; RECORD -> "Deal a pack"; else -> "Try reading cards" }), full())
        if (b != null) col.addView(text("${b.dealerWords}. ${b.vulnerableWords}.", 16f, Look.SOFT), below(2))
        if (mode == RECORD) col.addView(text("The app writes down who gets each card and keeps the deal as a new board.", 16f, Look.SOFT), below(2))
        val lay = "Lay the phone flat on the table, camera end away from you."
        val pass = "Pass each card face down, about two card lengths above the camera, with one printed corner uncovered."
        col.addView(when (mode) {
            PRACTICE -> steps(lay, pass, "One beep means the card was read. Its name appears here.")
            else -> steps(lay, "Shuffle a full pack of 52 cards.", pass, "Wait for the beep, then deal the card where the arrow points.")
        }, below(26))
        col.addView(Space(this), LinearLayout.LayoutParams(1, 0, 1f))
        if (isDeal) {
            val sit = choice({ "You sit: ${prefs.sitting.word}" }) { prefs.sitting = Seat.entries[(prefs.sitting.ordinal + 1) % 4] }
            val voice = choice({ if (prefs.voice) "Voice: on" else "Voice: off" }) { prefs.voice = !prefs.voice }
            col.addView(row(sit, voice), full())
            if (mode == RECORD) col.addView(choice({ if (prefs.randomSeats) "Seats: chosen at random" else "Seats: round the table" }) { prefs.randomSeats = !prefs.randomSeats }, below(10))
        }
        col.addView(status, below(10)); col.addView(start, below(10))
        return page(col)
    }

    private fun buildDeal(): View {
        cardView = text("", 120f, bold = true).apply {
            gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD; includeFontPadding = false; maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(24, 120, 2, android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        detail = text("", 19f).apply { gravity = Gravity.CENTER }
        recent = text("", 17f, Look.SOFT).apply { gravity = Gravity.CENTER; maxLines = if (isDeal) 2 else 5 }
        farArrow = ArrowView(this, Direction.ACROSS, Direction.LEFT, Direction.RIGHT)
        nearArrow = ArrowView(this, Direction.YOU)
        val col = column()
        if (isDeal) col.addView(farArrow, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1.5f)) else col.addView(Space(this), LinearLayout.LayoutParams(1, 0, 1f))
        col.addView(cardView, LinearLayout.LayoutParams(MATCH_PARENT, dp(if (isDeal) 72 else 170)))
        col.addView(detail, below(2)); col.addView(recent, below(4))
        if (isDeal) col.addView(nearArrow, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) }) else col.addView(Space(this), LinearLayout.LayoutParams(1, 0, 1f))
        col.addView(if (isDeal) row(hold("Hold to undo") { undo() }, hold("Hold to stop") { stop() }) else hold("Hold to stop") { stop() }, below(10))
        if (ownDeck) col.addView(hold("Hold to reset view") { learnView() }, below(8))
        col.padForSystemBars(dp(16)); return col
    }

    private fun showStatus() {
        status.text = problem ?: if (!loaded || camera == null) "Starting the camera…" else ""
        val ok = problem == null && loaded && camera != null
        start.isEnabled = ok; start.alpha = if (ok) 1f else .45f
    }

    // ---- dealing, main thread ----

    @OptIn(ExperimentalCamera2Interop::class)
    private fun startCamera() {
        if (!allowed()) return
        cameraAsked = true
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (isDestroyed) return@addListener
            try {
                val provider = future.get()
                // No preview: a picture of the card on the screen would give the hands away.
                val builder = ImageAnalysis.Builder()
                Camera2Interop.Extender(builder).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(s: CameraCaptureSession, r: CaptureRequest, result: TotalCaptureResult) {
                        exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: -1L
                        iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: -1
                    }
                })
                // The whole-card model needs the size of the videos it learned from. The corner reader learned from 1280x960.
                val size = if (ownDeck) android.util.Size(1600, 1200) else android.util.Size(1280, 960)
                val res = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
                val analysis = builder.setResolutionSelector(res)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    .also { it.setAnalyzer(worker, ::analyze) }
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, analysis).also { Shutter.automatic(it) }
                problem = null
            } catch (e: Exception) { cameraAsked = false; problem = "The front camera did not start: ${e.message}" }
            showStatus()
        }, ContextCompat.getMainExecutor(this))
    }

    private fun begin() {
        Shutter.fix(camera ?: return, 4_000_000L, exposureNs, iso)
        startRun()
    }

    /** Runs without a camera, so tests can feed in card readings. */
    internal fun startRun() {
        log = board?.let { HandLog(it.dealer, plan = it.plan.toMutableMap()) }
            ?: HandLog(prefs.sitting, plan = if (mode == RECORD && prefs.randomSeats) HandLog.randomPlan(java.security.SecureRandom()) else null)
        worker.execute { decoder = Decoder(allowRepeats = !isDeal) }
        point(null); refreshRecent(); keepGoing()
    }

    private fun keepGoing() { active = true; pane(dealPane); learnView() }

    /** For the owner's own pack, first learns what the camera sees with no card, and ignores that view from then on. */
    private fun learnView() {
        reading = false
        if (ownDeck) { show("Keep clear", Look.SOFT); detail.text = "Learning the empty view" }
        ui.postDelayed({ learn = true }, if (ownDeck) 2000 else 300)
    }

    internal fun ready() {
        if (!active) return
        tone?.startTone(ToneGenerator.TONE_PROP_ACK)
        show(if (isDeal && log.cards.isEmpty()) "Deal" else "Ready", Look.SOFT)
        detail.text = "Pass ${if (log.cards.isEmpty()) "the first" else "the next"} card over the camera"
    }

    private fun say(s: String) { if (prefs.voice) tts?.speak(s, TextToSpeech.QUEUE_FLUSH, null, s) }
    private fun point(d: Direction?, muted: Boolean = false) { farArrow.show(d, muted); nearArrow.show(d, muted) }
    private fun show(s: String, color: Int) { cardView.text = s; cardView.setTextColor(color) }

    internal fun onEvent(e: Decoder.Event) {
        if (!active) return
        val c = HandLog.fromModel(e.code)
        val open = !isDeal || prefs.showCards // may a card's name appear on screen?
        when {
            e is Decoder.Unsure -> {
                tone?.startTone(ToneGenerator.TONE_PROP_NACK); point(null)
                show(if (open) "${c?.label ?: "Joker"}?" else "Again", Look.AMBER)
                detail.text = "Not sure. Show that card again."
            }
            c == null -> { point(null); show("Joker", Look.SOFT); detail.text = "Set it aside. Jokers are not dealt."; say("Joker") }
            e is Decoder.Repeat -> if (open) {
                val i = log.cards.indexOf(c); show(c.label, Look.suit(c.suit)); detail.text = "Already read as card ${i + 1}"
                if (isDeal && i >= 0) point(Direction.of(log.seatOf(i), prefs.sitting), muted = true)
            } // hidden mode: a card lying in view must not disturb the current arrow
            else -> {
                tone?.startTone(ToneGenerator.TONE_PROP_PROMPT)
                log.cards += c
                if (isDeal) {
                    val seat = log.seatOf(log.cards.size - 1); val d = Direction.of(seat, prefs.sitting)
                    point(d)
                    if (prefs.showCards) show("${c.label}  ${seat.word}", Look.suit(c.suit)) else show(seat.word, Look.INK)
                    detail.text = "Card ${log.cards.size} of 52, ${d.words}"
                    say(if (prefs.showCards) "${c.spoken}, ${seat.word}" else seat.word)
                } else { show(c.label, Look.suit(c.suit)); detail.text = c.spoken; say(c.spoken) }
                refreshRecent()
                if (isDeal && log.complete) { reading = false; ui.postDelayed(lastCardDealt, 1800) } // time to deal the last card
            }
        }
    }

    private fun refreshRecent() {
        recent.text = if (isDeal) Seat.entries.joinToString("     ") { "$it ${log.count(it)}" }
            else log.cards.takeLast(13).dropLast(1).reversed().joinToString("  ") { it.label }
    }

    private fun undo() {
        val whole = log.complete; val c = log.cards.removeLastOrNull() ?: return
        worker.execute { decoder.forget("${c.rank}${c.suit.code}") }
        if (whole) { ui.removeCallbacks(lastCardDealt); reading = true }
        point(null); show("Undone", Look.SOFT)
        detail.text = "Show that card again as card ${log.cards.size + 1}."
        refreshRecent()
    }

    private fun halt() { active = false; reading = false; learn = false; ui.removeCallbacksAndMessages(null) }

    private fun stop() {
        halt()
        if (!isDeal || log.cards.isEmpty()) { finish(); return }
        if (log.complete) { complete(); return }
        val n = log.cards.size
        val go = primary("Keep dealing") { keepGoing() }
        val end = quiet("Stop without finishing") { finish() }
        val about = if (mode == FILE) "$n of 52 cards dealt. ${board!!.title} is not finished." else "$n of 52 cards dealt. Nothing is saved until every card has a seat."
        val fix = secondary("Enter the rest by hand") { startActivity(HandsActivity.fix(this, log, setId)); finish() }
        val o = if (mode == RECORD) outcome("$n", Look.AMBER, "Paused", about, go, fix, end)
            else outcome("$n", Look.AMBER, "Paused", about, go, end)
        pane(page(o))
    }

    private fun complete() {
        if (!log.complete) return
        halt()
        val set: BoardSet; val at: Int
        if (mode == FILE) {
            set = library.load(setId) ?: run { finish(); return }; at = index
            set.boards.getOrNull(at)?.let { it.dealt = true; library.save(set) }
        } else { val r = library.add(setId, log); set = r.first; at = r.second }
        pane(finished(set, at, if (mode == FILE) "dealt" else "saved") {
            val next = set.nextToDeal(at)
            if (mode == RECORD) primary("Deal another pack") { again(record(this, set.id)) }
            else if (next != null) primary("Deal Board ${set.boards[next].number}") { again(fromFile(this, set.id, next)) } else null
        })
    }

    private fun again(i: Intent) { startActivity(i); finish() }

    override fun onResume() {
        super.onResume()
        if (!cameraAsked && allowed()) startCamera()
    }
    override fun onStop() { if (active) { reading = false; learn = false }; super.onStop() }
    override fun onRestart() { super.onRestart(); if (active && !(isDeal && log.complete)) learnView() }

    override fun onDestroy() {
        closed = true; ui.removeCallbacksAndMessages(null)
        worker.execute { recognizer?.close(); recognizer = null; corners?.close(); corners = null }
        worker.shutdown(); tone?.release(); tts?.shutdown()
        super.onDestroy()
    }

    // ---- camera thread ----

    private fun analyze(image: ImageProxy) = image.use {
        val rec = recognizer; val cor = corners
        if (closed || cor == null || (!learn && !reading)) return@use
        var bgr: Mat? = null    // only for the owner's own pack
        try {
            if (learn) {
                rec?.learnEmpty(upright(image).also { bgr = it })
                learn = false; reading = true
                runOnUiThread { ready() }
                return@use
            }
            // Corners first; they expect the sensor's own landscape frame.
            val plane = image.planes[0]; val buf = plane.buffer; buf.rewind()
            val need = plane.rowStride * image.height
            if (pixels.size < need) pixels = ByteArray(need)
            buf.get(pixels, 0, minOf(need, buf.remaining()))
            val seen = cor.read(pixels, image.width, image.height, plane.rowStride)
            val r = if (rec != null && seen.values.none { it >= .8f }) rec.recognize(upright(image).also { bgr = it }) else null
            decoder.submit(image.imageInfo.timestamp / 1_000_000, seen, r?.code, r?.confidence ?: 0f)
                .forEach { e -> runOnUiThread { onEvent(e) } }
            r?.crop?.release()
        } catch (e: Exception) {
            runOnUiThread { if (active) detail.text = "Card reading stopped: ${e.message}" }
        } finally { bgr?.release() }
    }

    /** The camera frame as BGR, turned the way the phone is held. */
    private fun upright(image: ImageProxy): Mat {
        val plane = image.planes[0]
        val rgba = Mat(image.height, image.width, CvType.CV_8UC4, plane.buffer, plane.rowStride.toLong())
        val bgr = Mat(); Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR); rgba.release()
        when (image.imageInfo.rotationDegrees) {
            90 -> Core.rotate(bgr, bgr, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(bgr, bgr, Core.ROTATE_180)
            270 -> Core.rotate(bgr, bgr, Core.ROTATE_90_COUNTERCLOCKWISE)
        }
        return bgr
    }

    companion object {
        private const val MODE = "mode"
        private const val SET = "set"
        private const val BOARD = "board"
        private const val FILE = "file"
        private const val RECORD = "record"
        private const val PRACTICE = "practice"
        private fun make(c: Context, mode: String) = Intent(c, LiveActivity::class.java).putExtra(MODE, mode)
        fun practice(c: Context): Intent = make(c, PRACTICE)
        fun fromFile(c: Context, set: String, board: Int): Intent = make(c, FILE).putExtra(SET, set).putExtra(BOARD, board)
        /** [set] may be empty: the board then goes to today's own set. */
        fun record(c: Context, set: String): Intent = make(c, RECORD).putExtra(SET, set)
    }
}

/** The screen after a board was dealt or read. The hands stay hidden unless asked for. */
fun ComponentActivity.finished(set: BoardSet, at: Int, done: String, next: () -> View?): View {
    val b = set.boards[at]
    val show = secondary("Show the hands") { startActivity(HandsActivity.show(this, set.id, at)) }
    val back = quiet(if (done == "saved") "Save or share the file" else "Back to the boards") {
        startActivity(BoardsActivity.show(this, set.id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish()
    }
    val about = if (done == "saved") "It is in \"${set.name}\"." else if (set.nextToDeal(at) == null) "That was the last one. All boards are dealt." else "13 cards to each seat."
    return outcome("✓", Look.GREEN, "${b.title} $done", about, *listOfNotNull(next(), show, back).toTypedArray()).let(::page)
}
