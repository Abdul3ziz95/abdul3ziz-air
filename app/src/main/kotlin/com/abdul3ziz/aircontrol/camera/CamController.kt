package com.abdul3ziz.aircontrol.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.util.Size
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import java.util.concurrent.Executors
import com.abdul3ziz.aircontrol.gestures.Roi

class CamController(private val ctx: Context) : LifecycleOwner {
  private val reg = LifecycleRegistry(this)
  override val lifecycle: Lifecycle get() = reg
  private val main = androidx.core.content.ContextCompat.getMainExecutor(ctx)
  private val exec = Executors.newSingleThreadExecutor()
  private var provider: ProcessCameraProvider? = null
  private var analysis: ImageAnalysis? = null
  private var preview: Preview? = null
  private var camera: androidx.camera.core.Camera? = null
  private var lightT = 0L
  private var boosted = false
  /** Receives the part of the picture chosen by [window], upright. */
  var onFrame: ((Bitmap, Long, Roi) -> Unit)? = null
  /** Receives the whole picture, for the face, at most [faceGapMs] apart. */
  var onFull: ((Bitmap, Long) -> Unit)? = null
  var window: () -> Roi = { Roi.FULL }
  private val faceGapMs = 120L
  private var fullT = 0L
  var onError: ((String) -> Unit)? = null
  var minGapMs = 33L
  private var lastT = 0L
  @Volatile private var stopped = false
  private var buf: Bitmap? = null
  private var outBuf: Bitmap? = null
  private var fullBuf: Bitmap? = null
  private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
  private val mat = Matrix()
  fun start(w: Int, h: Int, lowLight: Boolean, withPreview: Boolean) {
    reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    reg.handleLifecycleEvent(Lifecycle.Event.ON_START)
    reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    val fut = ProcessCameraProvider.getInstance(ctx)
    fut.addListener({
      try { if (stopped) return@addListener; provider = fut.get(); bind(w, h, lowLight, withPreview) }
      catch (e: Exception) { onError?.invoke(e.message ?: "camera init") }
    }, main)
  }
  @SuppressLint("UnsafeOptInUsageError")
  @OptIn(ExperimentalCamera2Interop::class)
  private fun bind(w: Int, h: Int, lowLight: Boolean, withPreview: Boolean) {
    val p = provider ?: return
    p.unbindAll()
    val sel = ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size(w, h), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()
    val b = ImageAnalysis.Builder().setResolutionSelector(sel)
      .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
      .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
    if (lowLight) runCatching { Camera2Interop.Extender(b).setCaptureRequestOption(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 2) }
    val ia = b.build()
    ia.setAnalyzer(exec) { img ->
      try {
        val now = SystemClock.uptimeMillis()
        if (now - lastT >= minGapMs) {
          lastT = now
          val bmp = toBitmap(img)
          val rot = img.imageInfo.rotationDegrees
          val ts = img.imageInfo.timestamp / 1000000L
          val roi = window()
          val dst = outBuf.sized(bmp, rot).also { outBuf = it }
          render(bmp, rot, roi, dst)
          onFrame?.invoke(dst, ts, roi)
          val face = onFull
          if (face != null && now - fullT >= faceGapMs) {
            fullT = now
            val full = fullBuf.sized(bmp, rot).also { fullBuf = it }
            render(bmp, rot, Roi.FULL, full)
            face(full, ts)
          }
          // Judge the light where the hand is being looked at.
          if (now - lightT >= 1500) { lightT = now; adaptExposure(dst) }
        }
      } catch (_: Exception) {} finally { img.close() }
    }
    analysis = ia
    preview = if (withPreview) Preview.Builder().build() else null
    try {
      val cases = mutableListOf<UseCase>(ia)
      preview?.let { cases.add(it) }
      camera = p.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, *cases.toTypedArray())
    } catch (e: Exception) { onError?.invoke(e.message ?: "bind") }
  }
  /** Brightens the picture in a dim room and returns to normal when there is light again. */
  private fun adaptExposure(bmp: Bitmap) {
    val cam = camera ?: return
    val state = cam.cameraInfo.exposureState
    if (!state.isExposureCompensationSupported) return
    var sum = 0L
    for (i in 1..8) for (j in 1..8) {
      val c = bmp.getPixel(bmp.width * i / 9, bmp.height * j / 9)
      sum += (android.graphics.Color.red(c) * 3 + android.graphics.Color.green(c) * 6 + android.graphics.Color.blue(c)) / 10
    }
    val light = sum / 64
    val want = when { light < 60 -> true; light > 150 -> false; else -> boosted }
    if (want != boosted) {
      boosted = want
      runCatching { cam.cameraControl.setExposureCompensationIndex(if (want) state.exposureCompensationRange.upper / 2 else 0) }
    }
  }
  fun setPreview(sp: Preview.SurfaceProvider?) { preview?.setSurfaceProvider(sp) }
  fun stop() {
    stopped = true
    runCatching { analysis?.clearAnalyzer() }
    runCatching { provider?.unbindAll() }
    runCatching { reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
    // Wait for the frame in flight before the detector is closed.
    runCatching { exec.shutdown(); exec.awaitTermination(500, java.util.concurrent.TimeUnit.MILLISECONDS) }
    analysis = null; preview = null; provider = null; camera = null
    buf = null; outBuf = null; fullBuf = null
  }
  private fun toBitmap(img: ImageProxy): Bitmap {
    val w = img.width; val h = img.height
    var bmp = buf
    if (bmp == null || bmp.width != w || bmp.height != h) { bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); buf = bmp }
    val plane = img.planes[0]
    val buffer = plane.buffer
    buffer.rewind()
    val rowStride = plane.rowStride
    if (rowStride == w * 4) { bmp.copyPixelsFromBuffer(buffer) }
    else {
      val all = ByteArray(w * 4 * h)
      for (y in 0 until h) { buffer.position(y * rowStride); buffer.get(all, y * w * 4, w * 4) }
      bmp.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(all))
    }
    return bmp
  }
  /** The model's picture stays 640 on its long side whatever the camera delivers. */
  private fun Bitmap?.sized(src: Bitmap, deg: Int): Bitmap {
    val w = if (deg == 90 || deg == 270) src.height else src.width
    val h = if (deg == 90 || deg == 270) src.width else src.height
    val scale = minOf(1f, 640f / maxOf(w, h))
    val ow = (w * scale).toInt(); val oh = (h * scale).toInt()
    return if (this != null && width == ow && height == oh) this else Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888)
  }
  /** Turns [src] upright and draws its [roi] part over all of [dst]. */
  private fun render(src: Bitmap, deg: Int, roi: Roi, dst: Bitmap) {
    mat.reset(); mat.postRotate(deg.toFloat())
    val w = if (deg == 90 || deg == 270) src.height else src.width
    val h = if (deg == 90 || deg == 270) src.width else src.height
    when (deg) {
      90 -> mat.postTranslate(src.height.toFloat(), 0f)
      180 -> mat.postTranslate(src.width.toFloat(), src.height.toFloat())
      270 -> mat.postTranslate(0f, src.width.toFloat())
    }
    mat.postTranslate(-roi.left * w, -roi.top * h)
    mat.postScale(dst.width / (roi.s * w), dst.height / (roi.s * h))
    android.graphics.Canvas(dst).drawBitmap(src, mat, paint)
  }
}
