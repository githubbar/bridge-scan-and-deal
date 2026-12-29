import org.bridgecards.recognizer.*
import java.io.*
import java.nio.*
/** Runs the app's own Kotlin on raw RGBA frames; the ONNX models run in a Python child process. */
class PipeModels(models: String) : CornerModels {
    private val p = ProcessBuilder("python3", System.getenv("SERVE_PY") ?: "harness/serve.py", models).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    private val o = DataOutputStream(BufferedOutputStream(p.outputStream, 1 shl 20)); private val i = DataInputStream(BufferedInputStream(p.inputStream, 1 shl 20))
    private fun call(k: Int, n: Int, b: ByteArray, m: Int): FloatArray { o.writeInt(k); o.writeInt(n); o.write(b); o.flush(); val r = ByteArray(m * 4); i.readFully(r); val f = FloatArray(m); ByteBuffer.wrap(r).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(f); return f }
    override fun detect(rgb: ByteArray) = call(0, 1, rgb, 6 * 72 * 96)
    override fun classify(rgb: ByteArray, n: Int) = call(1, n, rgb, n * 18)
    fun close() { o.close(); p.waitFor() }
}
/** stdin lines: "path w h timeMs reset(0/1)". stdout: "R path card:conf:x:y:h:ux:uy ..." and "E path card" for tracker events. */
fun main(a: Array<String>) {
    val m = PipeModels(a[0]); val reader = CardReader(m); var tr = CardTracker(a.getOrNull(1) == "once"); var ns = 0L; var n = 0
    for (l in generateSequence(::readLine)) {
        val (p, w, h, t, r) = l.split(' '); if (r == "1") tr = CardTracker(a.getOrNull(1) == "once")
        val f = Frame(File(p).readBytes(), w.toInt(), h.toInt(), w.toInt() * 4)
        val s = System.nanoTime(); val rd = reader.read(f); ns += System.nanoTime() - s; n++
        println("R $p " + rd.joinToString(" ") { "${it.card.index}:${it.confidence}:${it.corner.x}:${it.corner.y}:${it.corner.height}:${it.corner.upX}:${it.corner.upY}" })
        tr.update(rd, t.toLong())?.let { println("E $p ${it.index}") }
    }
    m.close(); System.err.println("frames $n, ms/frame ${ns / 1e6 / maxOf(n, 1)}")
}
