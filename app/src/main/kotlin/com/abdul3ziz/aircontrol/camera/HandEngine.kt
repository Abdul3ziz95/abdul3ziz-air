package com.abdul3ziz.aircontrol.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.HandMath
import com.abdul3ziz.aircontrol.gestures.Roi
import com.abdul3ziz.aircontrol.gestures.RoiTracker
import com.abdul3ziz.aircontrol.gestures.Lm
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

/** Runs on the CPU, which behaves the same on every phone. */
class HandEngine(private val ctx: Context, private val onError: (String) -> Unit, private val onResult: (HandFrame?) -> Unit) {
  private var lm: HandLandmarker? = null
  @Volatile private var closed = false
  private var failed = false
  private val tracker = RoiTracker()
  private var hitRoi: Roi? = null
  /** Which window each frame still being analysed was cut from. */
  private val sent = java.util.concurrent.ConcurrentSkipListMap<Long, Roi>()

  fun window(): Roi = tracker.next()

  private fun create(): HandLandmarker {
    val bo = BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(Delegate.CPU).build()
    val o = HandLandmarker.HandLandmarkerOptions.builder()
      .setBaseOptions(bo).setRunningMode(RunningMode.LIVE_STREAM).setNumHands(1)
      // A lower tracking threshold keeps hold of the hand while it moves fast or the light is poor.
      .setMinHandDetectionConfidence(0.6f).setMinHandPresenceConfidence(0.55f).setMinTrackingConfidence(0.5f)
      .setResultListener { r: HandLandmarkerResult, img -> deliver(r, img.width.toFloat() / img.height) }
      .setErrorListener { e -> onError(e.message ?: "hand") }
      .build()
    return HandLandmarker.createFromOptions(ctx, o)
  }

  private fun ensure(): HandLandmarker? {
    if (lm == null && !failed) lm = try { create() } catch (e: Exception) { failed = true; onError(e.message ?: "model"); null }
    return lm
  }

  private fun deliver(r: HandLandmarkerResult, aspect: Float) {
    val ts = r.timestampMs()
    val roi = sent[ts] ?: Roi.FULL
    sent.headMap(ts, true).clear()
    val now = SystemClock.uptimeMillis()
    val l = r.landmarks().firstOrNull()
    if (l == null || l.size < 21) {
      tracker.missed(now, roi)
      // The first picture after the window moved often shows nothing: that is not a lost hand.
      val moved = hitRoi != null && roi != hitRoi
      hitRoi = null
      if (!moved) onResult(null)
      return
    }
    hitRoi = roi
    val side = r.handedness().firstOrNull()?.firstOrNull()
    // This model version labels an unmirrored picture with the person's own hands, which is what
    // ImageAnalysis delivers (google-ai-edge/mediapipe issue 6376).
    val right = side?.categoryName() == "Right"
    val pts = l.map { Lm(1f - (roi.left + it.x() * roi.s), roi.top + it.y() * roi.s, it.z() * roi.s) }
    val world = r.worldLandmarks().firstOrNull()?.takeIf { it.size >= 21 }?.map { Lm(it.x(), it.y(), it.z()) }
    val frame = HandFrame(pts, right, now, world, aspect, side?.score() ?: 0f, ts)
    val (px, py) = HandMath.palm(frame)
    val trusted = tracker.found(now, 1f - px, py, HandMath.size(frame), roi)
    onResult(if (trusted) frame else null)
  }

  fun send(bmp: Bitmap, ts: Long, roi: Roi) {
    if (closed) return
    val detector = ensure() ?: return
    sent[ts] = roi
    while (sent.size > 30) sent.pollFirstEntry()
    runCatching { detector.detectAsync(BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build(), ts) }
  }

  fun close() {
    closed = true
    runCatching { lm?.close() }; lm = null
  }
}
