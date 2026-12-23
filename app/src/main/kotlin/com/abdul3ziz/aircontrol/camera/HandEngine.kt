package com.abdul3ziz.aircontrol.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.Lm
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandEngine(ctx: Context, gpu: Boolean, sens: Float, private val mirror: Boolean, private val onResult: (HandFrame?) -> Unit) {
  private var lm: HandLandmarker? = null
  var initError: String? = null; private set
  init {
    lm = try { create(ctx, if (gpu) Delegate.GPU else Delegate.CPU, sens) }
    catch (e: Exception) { runCatching { create(ctx, Delegate.CPU, sens) }.onFailure { initError = it.message }.getOrNull() }
  }
  private fun create(ctx: Context, del: Delegate, sens: Float): HandLandmarker {
    val bo = BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(del).build()
    return HandLandmarker.createFromOptions(ctx, opts(bo, sens))
  }
  private fun opts(bo: BaseOptions, sens: Float) =
    HandLandmarker.HandLandmarkerOptions.builder()
      .setBaseOptions(bo).setRunningMode(RunningMode.LIVE_STREAM).setNumHands(1)
      .setMinHandDetectionConfidence(sens).setMinHandPresenceConfidence(sens).setMinTrackingConfidence(sens)
      .setResultListener { r: HandLandmarkerResult, _ -> deliver(r) }
      .setErrorListener { }
      .build()
  private fun deliver(r: HandLandmarkerResult) {
    val l = r.landmarks().firstOrNull()
    if (l == null || l.size < 21) { onResult(null); return }
    val rawRight = (r.handedness().firstOrNull()?.firstOrNull()?.categoryName() ?: "Right") == "Right"
    val pts = l.map { Lm(if (mirror) 1f - it.x() else it.x(), it.y(), it.z()) }
    val world = r.worldLandmarks().firstOrNull()?.takeIf { it.size >= 21 }?.map { Lm(it.x(), it.y(), it.z()) }
    onResult(HandFrame(pts, !rawRight, SystemClock.uptimeMillis(), world))
  }
  fun send(bmp: Bitmap, ts: Long) { runCatching { lm?.detectAsync(BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build(), ts) } }
  fun close() { runCatching { lm?.close() }; lm = null }
}
