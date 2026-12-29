package org.bridgecards.demo

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import org.bridgecards.recognizer.Camera2Recognizer
import org.bridgecards.recognizer.Card
import org.bridgecards.recognizer.Hint

/** Shows the suit and rank of the card held above the front camera. */
class StandaloneActivity : Activity(), Camera2Recognizer.Listener {
    private lateinit var view: CardView
    private lateinit var recognizer: Camera2Recognizer
    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        asked = savedInstanceState?.getBoolean("asked") ?: false
        view = CardView(this)
        setContentView(view)
        recognizer = Camera2Recognizer(applicationContext, this)
        // The white screen is the lamp for the underside of the card.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
    }

    override fun onStart() {
        super.onStart()
        when {
            checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> begin()
            !asked -> { asked = true; requestPermissions(arrayOf(Manifest.permission.CAMERA), 1) }
            else -> showPermissionHelp()
        }
    }

    override fun onStop() { recognizer.stop(); super.onStop() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("asked", asked)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (grantResults.isEmpty()) return      // interrupted; onStart decides
        if (grantResults[0] == PackageManager.PERMISSION_GRANTED) begin() else showPermissionHelp()
    }

    private fun begin() {
        view.setOnClickListener(null); view.isClickable = false
        view.message = getString(R.string.hint_no_card)
        recognizer.start()
    }

    private fun showPermissionHelp() {
        view.message = getString(R.string.need_camera)
        view.setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
    }

    override fun onCard(card: Card) { view.card = card }

    override fun onHint(hint: Hint) {
        view.message = when (hint) {
            Hint.NO_CARD -> getString(R.string.hint_no_card)
            Hint.HOLD_STEADY -> getString(R.string.hint_hold_steady)
            Hint.ONE_CARD_AT_A_TIME -> getString(R.string.hint_one_card)
            Hint.CARD_READ -> ""
        }
    }

    override fun onError(error: Throwable) { view.message = getString(R.string.camera_failed) }
}
