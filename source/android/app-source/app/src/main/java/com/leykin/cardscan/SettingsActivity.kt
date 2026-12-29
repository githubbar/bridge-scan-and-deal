package com.leykin.cardscan

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

class SettingsActivity : ComponentActivity() {
    private lateinit var report: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = Prefs(this); val col = column()
        col.addView(topBar("Settings"), full())
        fun option(name: String, about: String, now: () -> String, change: () -> Unit) {
            val words = column().apply { addView(text(name, 17f, bold = true)); addView(text(about, 14f, Look.SOFT)) }
            col.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); addView(choice(now, change), LinearLayout.LayoutParams(dp(124), WRAP_CONTENT).apply { leftMargin = dp(12) })
            }, below(18))
        }
        option("You sit", "Your seat at the bottom edge of the phone.", { p.sitting.word }) { p.sitting = Seat.entries[(p.sitting.ordinal + 1) % 4] }
        option("Voice", "Says the seat for each card.", { if (p.voice) "On" else "Off" }) { p.voice = !p.voice }
        option("Card names while dealing", "Keep this off, or the dealer will learn the hands.", { if (p.showCards) "Shown" else "Hidden" }) { p.showCards = !p.showCards }
        option("Your pack", "Choose Bridge2Math only for that exact pack. It can then also read cards with covered corners.",
            { if (p.ownDeck) "Bridge2Math" else "Any pack" }) { p.ownDeck = !p.ownDeck }
        col.addView(text("Privacy", 20f, bold = true), below(30))
        col.addView(text("Cards are read on this phone. The app has no internet access and keeps no pictures. Boards stay here until you save or share them.", 15f, Look.SOFT), below(4))
        col.addView(text("About", 20f, bold = true), below(24))
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
        col.addView(text("Bridge Scan and Deal $version\n\nUses OpenCV, ONNX Runtime (MIT License), and AndroidX CameraX. OpenCV, AndroidX and Kotlin are under the Apache License 2.0.", 15f, Look.SOFT), below(4))
        col.addView(text("Camera", 20f, bold = true), below(24))
        report = text("", 14f, Look.SOFT).apply { setTextIsSelectable(true) }
        col.addView(report, below(4))
        setContentView(ScrollView(this).apply { addView(col); padForSystemBars(dp(20), dp(8), dp(24)); clipToPadding = false }); statusBarOn(false)
    }

    override fun onResume() { super.onResume(); report.text = CameraReport.build(this) }
}
