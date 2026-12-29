package org.bridgecards.demo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.bridgecards.recognizer.Card
import org.bridgecards.recognizer.CardRecognizer
import org.bridgecards.recognizer.Hint

/** Shows the suit and rank of the card held above the front camera. */
class MainActivity : ComponentActivity(), CardRecognizer.Listener {
    private lateinit var view: CardView
    private lateinit var recognizer: CardRecognizer
    private var asked = false

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) begin() else showPermissionHelp()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        asked = savedInstanceState?.getBoolean("asked") ?: false
        view = CardView(this)
        setContentView(view)
        recognizer = CardRecognizer(applicationContext, this)
        // The white screen is the lamp for the underside of the card.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
    }

    override fun onStart() {
        super.onStart()
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> begin()
            !asked -> { asked = true; permission.launch(Manifest.permission.CAMERA) }
            else -> showPermissionHelp()
        }
    }

    override fun onStop() { recognizer.stop(); super.onStop() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("asked", asked)
    }

    private fun begin() {
        view.setOnClickListener(null); view.isClickable = false
        view.message = getString(R.string.hint_no_card)
        recognizer.start(this)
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
