package com.leykin.cardscan

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera

@OptIn(ExperimentalCamera2Interop::class)
object Shutter {
    /** Fixes a short shutter time, raising ISO to compensate, so that a moving card smears less. */
    fun fix(cam: Camera, shutterNs: Long, exposureNs: Long, iso: Int) {
        if (shutterNs == 0L || exposureNs <= 0 || iso <= 0) return
        val range = Camera2CameraInfo.from(cam.cameraInfo)
            .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE) ?: return
        val wanted = (iso.toDouble() * exposureNs / shutterNs).coerceAtMost(100_000.0).toInt()
        Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(
            CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs)
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, range.clamp(wanted))
                .build())
    }

    fun automatic(cam: Camera) { Camera2CameraControl.from(cam.cameraControl).clearCaptureRequestOptions() }
}
