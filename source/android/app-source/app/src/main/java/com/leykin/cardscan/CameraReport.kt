package com.leykin.cardscan

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics as CC
import android.hardware.camera2.CameraManager
import android.os.Build

object CameraReport {
    fun build(context: Context): String = buildString {
        appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        try {
            val cm = context.getSystemService(CameraManager::class.java)
            val fronts = cm.cameraIdList.filter {
                cm.getCameraCharacteristics(it).get(CC.LENS_FACING) == CC.LENS_FACING_FRONT
            }
            if (fronts.isEmpty()) appendLine("No front camera reported.")
            fronts.forEach { describe(it, cm.getCameraCharacteristics(it)) }
        } catch (e: Exception) {
            appendLine("Could not read camera details: ${e.message}")
        }
    }.trim()

    private fun StringBuilder.describe(id: String, c: CC) {
        appendLine("\nFront camera $id")
        // The API reports 0 for fixed-focus lenses; otherwise the nearest focus in diopters (1/m).
        val minFocus = c.get(CC.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        appendLine(
            when {
                minFocus == null -> "Focus: not reported (probably fixed)"
                minFocus == 0f -> "Focus: FIXED (cannot refocus on a close card)"
                else -> "Focus: ADJUSTABLE, nearest about %.0f cm".format(100 / minFocus)
            }
        )
        val f = c.get(CC.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val n = c.get(CC.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull()
        val sensor = c.get(CC.SENSOR_INFO_PHYSICAL_SIZE)
        appendLine("Lens: ${f ?: "?"} mm, f/${n ?: "?"}, sensor ${sensor ?: "?"} mm")
        if ((minFocus == null || minFocus == 0f) && f != null && n != null) {
            val b = listOf(8f, 12f, 16f).joinToString(", ") {
                "%.0f cm: %.1f mm".format(it, Optics.blurOnCardMm(f, n, it, 50f))
            }
            appendLine("Estimated blur on card, if focused at 50 cm: $b")
        }
        val caps = c.get(CC.REQUEST_AVAILABLE_CAPABILITIES)?.toList().orEmpty()
        val manual = CC.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps
        appendLine("Manual shutter: ${if (manual) "yes" else "no"}")
        c.get(CC.SENSOR_INFO_EXPOSURE_TIME_RANGE)?.let {
            appendLine("Fastest shutter: 1/${1_000_000_000L / it.lower.coerceAtLeast(1)} s")
        }
        c.get(CC.SENSOR_INFO_SENSITIVITY_RANGE)?.let { appendLine("ISO range: ${it.lower} to ${it.upper}") }
        c.get(CC.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.YUV_420_888)
            ?.maxByOrNull { it.width.toLong() * it.height }?.let { appendLine("Largest live frame: $it") }
    }
}
