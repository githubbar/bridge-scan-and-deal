package com.leykin.cardscan

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** The full text of one license. A list of paragraphs, because the longest text is too slow as a single view. */
class LicenseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (name, file) = FILES[intent.getIntExtra(WHICH, 0)]
        val parts = assets.open("licenses/$file").bufferedReader().use { it.readText() }.split(Regex("\n\\s*\n")).filter { it.isNotBlank() }
        val list = ListView(this).apply {
            divider = null; isFastScrollEnabled = true
            adapter = object : BaseAdapter() {
                override fun getCount() = parts.size
                override fun getItem(at: Int) = parts[at]
                override fun getItemId(at: Int) = at.toLong()
                override fun isEnabled(at: Int) = false
                override fun getView(at: Int, old: View?, parent: ViewGroup) =
                    ((old as? TextView) ?: text("", 14f).apply { setPadding(0, dp(6), dp(12), dp(6)) }).apply { text = parts[at] }
            }
        }
        val col = column()
        col.addView(topBar(name), full()); col.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        col.padForSystemBars(dp(20), dp(8), dp(8)); setContentView(col); statusBarOn(false)
    }

    companion object {
        private const val WHICH = "which"
        val FILES = listOf("This app: GPL version 3" to "gpl-3.0.txt", "OpenCV" to "opencv.txt", "ONNX Runtime" to "onnx-runtime.txt",
            "AndroidX and Kotlin" to "android-libraries.txt", "Apache License 2.0" to "apache-2.0.txt")
        fun show(c: Context, which: Int): Intent = Intent(c, LicenseActivity::class.java).putExtra(WHICH, which)
    }
}
