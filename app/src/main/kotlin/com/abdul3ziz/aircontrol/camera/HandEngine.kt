package com.abdul3ziz.aircontrol.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.Lm
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

/**
 * Runs on the GPU when the phone can, otherwise on the CPU. The detector is created on the thread
 * that feeds it, which the GPU delegate needs.
 */
class HandEngine(private val ctx: Context, private val onError: (String) -> Unit, private val onResult: (HandFrame?) -> Unit) {
  private var lm: HandLandmarker? = null
  private val prefs = ctx.getSharedPreferences("engine", Context.MODE_PRIVATE)
  @Volatile private var useGpu: Boolean
  @Volatile private var rebuild = false
  @Volatile private var proven = false
  @Volatile private var closed = false
  private var failed = false

  init {
    // A GPU start that never produced a result took the app down last time: stay on the CPU.
    if (prefs.getBoolean("gpuPending", false)) prefs.edit().putBoolean("gpuBad", true).putBoolean("gpuPending", false).apply()
    useGpu = !prefs.getBoolean("gpuBad", false)
  }

  private fun create(): HandLandmarker {
    val bo = BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(if (useGpu) Delegate.GPU else Delegate.CPU).build()
    val o = HandLandmarker.HandLandmarkerOptions.builder()
      .setBaseOptions(bo).setRunningMode(RunningMode.LIVE_STREAM).setNumHands(1)
      // A lower tracking threshold keeps hold of the hand while it moves fast or the light is poor.
      .setMinHandDetectionConfidence(0.5f).setMinHandPresenceConfidence(0.45f).setMinTrackingConfidence(0.4f)
      .setResultListener { r: HandLandmarkerResult, img -> deliver(r, img.width.toFloat() / img.height) }
      .setErrorListener { e -> if (useGpu) fallBack() else onError(e.message ?: "hand") }
      .build()
    return HandLandmarker.createFromOptions(ctx, o)
  }

  private fun fallBack() {
    useGpu = false; rebuild = true
    prefs.edit().putBoolean("gpuBad", true).putBoolean("gpuPending", false).apply()
  }

  private fun ensure(): HandLandmarker? {
    if (rebuild) { rebuild = false; runCatching { lm?.close() }; lm = null }
    lm?.let { return it }
    if (failed) return null
    if (useGpu && !proven) prefs.edit().putBoolean("gpuPending", true).commit()
    lm = try { create() } catch (e: Exception) {
      if (useGpu) { fallBack(); rebuild = false }
      try { create() } catch (e2: Exception) { failed = true; onError(e2.message ?: "model"); null }
    }
    return lm
  }

  private fun deliver(r: HandLandmarkerResult, aspect: Float) {
    if (useGpu && !proven) { proven = true; prefs.edit().putBoolean("gpuPending", false).apply() }
    val l = r.landmarks().firstOrNull()
    if (l == null || l.size < 21) { onResult(null); return }
    val side = r.handedness().firstOrNull()?.firstOrNull()
    // The model labels hands for a mirrored picture; this picture is not mirrored, so the label is swapped.
    val right = side?.categoryName() == "Left"
    val pts = l.map { Lm(1f - it.x(), it.y(), it.z()) }
    val world = r.worldLandmarks().firstOrNull()?.takeIf { it.size >= 21 }?.map { Lm(it.x(), it.y(), it.z()) }
    onResult(HandFrame(pts, right, SystemClock.uptimeMillis(), world, aspect, side?.score() ?: 0f))
  }

  fun send(bmp: Bitmap, ts: Long) {
    if (closed) return
    val detector = ensure() ?: return
    runCatching { detector.detectAsync(BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build(), ts) }
      .onFailure { if (useGpu) fallBack() }
  }

  fun close() {
    closed = true
    // Closed before the first result is not a GPU failure.
    if (useGpu && !proven) prefs.edit().putBoolean("gpuPending", false).apply()
    runCatching { lm?.close() }; lm = null
  }
}
