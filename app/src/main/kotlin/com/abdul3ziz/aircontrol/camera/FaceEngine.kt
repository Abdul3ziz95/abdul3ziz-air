package com.abdul3ziz.aircontrol.camera

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

/** Reports how far the mouth is open (0..1), or null when no face is visible. */
class FaceEngine(ctx: Context, private val onResult: (Float?) -> Unit) {
  private var lm: FaceLandmarker? = null
  private var lastT = 0L
  var initError: String? = null; private set
  init {
    lm = runCatching {
      val bo = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()
      val o = FaceLandmarker.FaceLandmarkerOptions.builder()
        .setBaseOptions(bo).setRunningMode(RunningMode.LIVE_STREAM).setNumFaces(1)
        .setOutputFaceBlendshapes(true)
        .setResultListener { r: FaceLandmarkerResult, _ -> deliver(r) }
        .setErrorListener { }
        .build()
      FaceLandmarker.createFromOptions(ctx, o)
    }.onFailure { initError = it.message }.getOrNull()
  }
  private fun deliver(r: FaceLandmarkerResult) {
    val shapes = r.faceBlendshapes().orElse(null)?.firstOrNull()
    onResult(shapes?.firstOrNull { it.categoryName() == "jawOpen" }?.score())
  }
  // About 8 checks a second is enough for the mouth and saves battery.
  fun send(bmp: Bitmap, ts: Long) {
    if (ts - lastT < 120) return
    lastT = ts
    runCatching { lm?.detectAsync(BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build(), ts) }
  }
  fun close() { runCatching { lm?.close() }; lm = null }
}
