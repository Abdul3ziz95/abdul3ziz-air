# -*- coding: utf-8 -*-
FILES = {}

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/data/Data.kt"] = r'''package com.abdul3ziz.aircontrol.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.abdul3ziz.aircontrol.gestures.HandFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

enum class GestureId { SWIPE_UP, SWIPE_DOWN, SWIPE_LEFT, SWIPE_RIGHT, PALM, FIST, THUMB_UP, THUMB_DOWN, INDEX, TWO, PINCH }
enum class ActionId { NEXT_VIDEO, PREV_VIDEO, SWIPE_LEFT, SWIPE_RIGHT, PAUSE, PLAY, TOGGLE_PLAY, VOL_UP, VOL_DOWN, BACK, HOME, RECENTS, NOTIFS, SCREENSHOT, TAP_CENTER, CURSOR, SCROLL, CLICK, NONE }

@Serializable
data class Profile(val id: String, val name: String, val packages: List<String> = emptyList(), val map: Map<String, String> = emptyMap(), val enabled: Boolean = true, val mediaTapFallback: Boolean = true)

object Defaults {
  val map = mapOf(
    "SWIPE_UP" to "NEXT_VIDEO", "SWIPE_DOWN" to "PREV_VIDEO", "SWIPE_LEFT" to "SWIPE_LEFT", "SWIPE_RIGHT" to "SWIPE_RIGHT",
    "PALM" to "PAUSE", "FIST" to "PLAY", "THUMB_UP" to "VOL_UP", "THUMB_DOWN" to "VOL_DOWN",
    "INDEX" to "CURSOR", "TWO" to "SCROLL", "PINCH" to "CLICK")
  fun profiles() = listOf(
    Profile("tiktok", "TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), map),
    Profile("instagram", "Instagram", listOf("com.instagram.android"), map),
    Profile("youtube", "YouTube", listOf("com.google.android.youtube"), map, mediaTapFallback = false),
    Profile("snapchat", "Snapchat", listOf("com.snapchat.android"), map),
    Profile("facebook", "Facebook", listOf("com.facebook.katana"), map),
    Profile("browser", "Browser", listOf("com.android.chrome", "org.mozilla.firefox", "com.opera.browser", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser"), map),
    Profile("gallery", "Gallery", listOf("com.hihonor.gallery", "com.sec.android.gallery3d", "com.miui.gallery", "com.coloros.gallery3d", "com.google.android.apps.photos"), map),
    Profile("general", "General", emptyList(), map, mediaTapFallback = false))
}

@Serializable
data class Settings(
  val lang: String = "ar", val theme: String = "system", val onlySelected: Boolean = true,
  val activeFps: Int = 24, val idleFps: Int = 8, val resW: Int = 640, val resH: Int = 480,
  val gpu: Boolean = false, val sensitivity: Float = 0.5f,
  val swipeDist: Float = 0.22f, val swipeVel: Float = 0.8f, val holdMs: Int = 500, val cooldownMs: Int = 700,
  val pinchClose: Float = 0.30f, val mirror: Boolean = true, val hand: String = "any",
  val handMin: Float = 0.06f, val handMax: Float = 0.60f, val lowLight: Boolean = false,
  val bubble: Boolean = true, val bubbleSize: Int = 64, val bubbleAlpha: Float = 0.9f, val bubbleX: Int = 20, val bubbleY: Int = 300,
  val deadZone: Float = 0.006f, val cursorMc: Float = 1.2f, val scrollStep: Float = 0.07f, val haptics: Boolean = true)

class Store(ctx: Context) {
  private val ds = PreferenceDataStoreFactory.create { ctx.preferencesDataStoreFile("air") }
  val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val kS = stringPreferencesKey("settings")
  private val kP = stringPreferencesKey("profiles")
  val settings: Flow<Settings> = ds.data.map { p -> p[kS]?.let { json.decodeFromString(Settings.serializer(), it) } ?: Settings() }
  val profiles: Flow<List<Profile>> = ds.data.map { p -> p[kP]?.let { json.decodeFromString(ListSerializer(Profile.serializer()), it) } ?: Defaults.profiles() }
  suspend fun setSettings(s: Settings) { ds.edit { it[kS] = json.encodeToString(Settings.serializer(), s) } }
  suspend fun setProfiles(l: List<Profile>) { ds.edit { it[kP] = json.encodeToString(ListSerializer(Profile.serializer()), l) } }
}

@Serializable
data class LogEntry(val t: Long, val gesture: String, val action: String, val pkg: String)

object EventLog {
  private lateinit var file: File
  private val json = Json { ignoreUnknownKeys = true }
  val entries = MutableStateFlow<List<LogEntry>>(emptyList())
  fun init(ctx: Context) {
    file = File(ctx.filesDir, "events.jsonl")
    if (file.exists()) entries.value = file.readLines().mapNotNull { runCatching { json.decodeFromString(LogEntry.serializer(), it) }.getOrNull() }.takeLast(500)
  }
  fun add(gesture: String, action: String, pkg: String) {
    val e = LogEntry(System.currentTimeMillis(), gesture, action, pkg)
    val l = (entries.value + e).takeLast(500)
    entries.value = l
    runCatching { file.writeText(l.joinToString("\n") { json.encodeToString(LogEntry.serializer(), it) }) }
  }
  fun clear() { entries.value = emptyList(); runCatching { file.delete() } }
  fun export(): String = entries.value.joinToString("\n") { json.encodeToString(LogEntry.serializer(), it) }
}

object Recorder {
  val recording = MutableStateFlow(false)
  var lastFile: String? = null; private set
  private var writer: java.io.BufferedWriter? = null
  fun start(ctx: Context) {
    val dir = ctx.getExternalFilesDir("recordings") ?: ctx.filesDir
    dir.mkdirs()
    val f = File(dir, "hand-" + System.currentTimeMillis() + ".jsonl")
    writer = f.bufferedWriter(); lastFile = f.absolutePath; recording.value = true
  }
  fun write(f: HandFrame) {
    if (!recording.value) return
    val pts = f.lm.joinToString(",") { "[" + it.x + "," + it.y + "]" }
    runCatching { writer?.write("{\"t\":" + f.t + ",\"right\":" + f.right + ",\"lm\":[" + pts + "]}\n") }
  }
  fun stop() { recording.value = false; runCatching { writer?.flush(); writer?.close() }; writer = null }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/core/Bus.kt"] = r'''package com.abdul3ziz.aircontrol.core

import androidx.camera.view.PreviewView
import com.abdul3ziz.aircontrol.gestures.HandFrame
import kotlinx.coroutines.flow.MutableStateFlow

object Bus {
  val running = MutableStateFlow(false)
  val paused = MutableStateFlow(false)
  val camState = MutableStateFlow("off")
  val hand = MutableStateFlow(false)
  val lastGesture = MutableStateFlow("")
  val lastAction = MutableStateFlow("")
  val fps = MutableStateFlow(0)
  val pose = MutableStateFlow("")
  val pinch = MutableStateFlow(0f)
  val handSize = MutableStateFlow(0f)
  val holdProgress = MutableStateFlow(0f)
  val activePkg = MutableStateFlow("")
  val activeProfile = MutableStateFlow("")
  val a11y = MutableStateFlow(false)
  val debugOpen = MutableStateFlow(false)
  val bubbleHidden = MutableStateFlow(false)
  val cursor = MutableStateFlow<Triple<Float, Float, Boolean>?>(null)
  val clickFlash = MutableStateFlow(0L)
  val frame = MutableStateFlow<HandFrame?>(null)
  val previewProvider = MutableStateFlow<PreviewView.SurfaceProvider?>(null)
  fun togglePause() { paused.value = !paused.value }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/core/Loc.kt"] = r'''package com.abdul3ziz.aircontrol.core

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object Loc {
  fun wrap(ctx: Context, lang: String): Context {
    if (lang == "system") return ctx
    val l = Locale(lang)
    val c = Configuration(ctx.resources.configuration)
    c.setLocale(l); c.setLayoutDirection(l)
    return ctx.createConfigurationContext(c)
  }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/camera/CamController.kt"] = r'''package com.abdul3ziz.aircontrol.camera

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

class CamController(private val ctx: Context) : LifecycleOwner {
  private val reg = LifecycleRegistry(this)
  override val lifecycle: Lifecycle get() = reg
  private val main = androidx.core.content.ContextCompat.getMainExecutor(ctx)
  private val exec = Executors.newSingleThreadExecutor()
  private var provider: ProcessCameraProvider? = null
  private var analysis: ImageAnalysis? = null
  private var preview: Preview? = null
  var onFrame: ((Bitmap, Long) -> Unit)? = null
  var onError: ((String) -> Unit)? = null
  var minGapMs = 33L
  private var lastT = 0L
  private var buf: Bitmap? = null
  private var rotBuf: Bitmap? = null
  private val mat = Matrix()
  fun start(w: Int, h: Int, lowLight: Boolean, withPreview: Boolean) {
    reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    reg.handleLifecycleEvent(Lifecycle.Event.ON_START)
    reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    val fut = ProcessCameraProvider.getInstance(ctx)
    fut.addListener({
      try { provider = fut.get(); bind(w, h, lowLight, withPreview) }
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
          val out = if (rot != 0) rotate(bmp, rot) else bmp
          onFrame?.invoke(out, img.imageInfo.timestamp / 1000000L)
        }
      } catch (_: Exception) {} finally { img.close() }
    }
    analysis = ia
    preview = if (withPreview) Preview.Builder().build() else null
    try {
      val cases = mutableListOf<UseCase>(ia)
      preview?.let { cases.add(it) }
      p.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, *cases.toTypedArray())
    } catch (e: Exception) { onError?.invoke(e.message ?: "bind") }
  }
  fun setPreview(sp: PreviewView.SurfaceProvider?) { preview?.setSurfaceProvider(sp) }
  fun stop() {
    runCatching { provider?.unbindAll() }
    runCatching { reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
    runCatching { exec.shutdown() }
    analysis = null; preview = null; provider = null
    buf?.recycle(); buf = null; rotBuf?.recycle(); rotBuf = null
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
  private fun rotate(src: Bitmap, deg: Int): Bitmap {
    mat.reset(); mat.postRotate(deg.toFloat())
    val w = if (deg == 90 || deg == 270) src.height else src.width
    val h = if (deg == 90 || deg == 270) src.width else src.height
    var dst = rotBuf
    if (dst == null || dst.width != w || dst.height != h) { dst = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); rotBuf = dst }
    when (deg) {
      90 -> mat.postTranslate(src.height.toFloat(), 0f)
      180 -> mat.postTranslate(src.width.toFloat(), src.height.toFloat())
      270 -> mat.postTranslate(0f, src.width.toFloat())
    }
    val c = android.graphics.Canvas(dst)
    c.drawColor(android.graphics.Color.BLACK)
    c.drawBitmap(src, mat, null)
    return dst
  }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/camera/HandEngine.kt"] = r'''package com.abdul3ziz.aircontrol.camera

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.Lm
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

class HandEngine(ctx: Context, gpu: Boolean, sens: Float, private val mirror: Boolean, private val onResult: (HandFrame?) -> Unit) {
  private var lm: HandLandmarker? = null
  init {
    lm = try { create(ctx, if (gpu) BaseOptions.Delegate.GPU else BaseOptions.Delegate.CPU, sens) }
    catch (e: Exception) { runCatching { create(ctx, BaseOptions.Delegate.CPU, sens) }.getOrNull() }
  }
  private fun create(ctx: Context, del: BaseOptions.Delegate, sens: Float): HandLandmarker {
    val bo = BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(del).build()
    return HandLandmarker.createFromOptions(ctx, opts(bo, sens))
  }
  private fun opts(bo: BaseOptions, sens: Float) =
    com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerOptions.builder()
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
    onResult(HandFrame(pts, !rawRight, SystemClock.uptimeMillis()))
  }
  fun send(bmp: Bitmap, ts: Long) { runCatching { lm?.detectAsync(bmp, ts) } }
  fun close() { runCatching { lm?.close() }; lm = null }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/service/Exec.kt"] = r'''package com.abdul3ziz.aircontrol.service

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.a11y.AirAccessibility
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.gestures.Dir

object Exec {
  fun swipe(d: Dir, dur: Long = 280) { AirAccessibility.instance?.swipe(d, dur) }
  fun scroll(dy: Float) { AirAccessibility.instance?.scroll(dy) }
  fun tap(x: Float, y: Float) { AirAccessibility.instance?.tap(x, y) }
  fun tapCenter() = tap(0.5f, 0.5f)
  fun global(a: ActionId) { AirAccessibility.instance?.global(a) }
  private fun am() = App.ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  fun volume(up: Boolean) {
    am().adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
  }
  fun media(play: Boolean?, fallbackTap: Boolean) {
    val a = am()
    val key = when (play) { true -> KeyEvent.KEYCODE_MEDIA_PLAY; false -> KeyEvent.KEYCODE_MEDIA_PAUSE; null -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE }
    a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
    a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    if (fallbackTap) Handler(Looper.getMainLooper()).postDelayed({ if (!a.isMusicActive) tapCenter() }, 250)
  }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/a11y/AirAccessibility.kt"] = r'''package com.abdul3ziz.aircontrol.a11y

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.core.Loc
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.data.Settings
import com.abdul3ziz.aircontrol.gestures.Dir
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AirAccessibility : AccessibilityService() {
  companion object { var instance: AirAccessibility? = null }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var bubble: BubbleView? = null
  private var cursor: CursorView? = null
  private lateinit var wm: WindowManager
  private var lang = "ar"
  private var lastSettings: Settings? = null
  private val handler = Handler(Looper.getMainLooper())
  override fun onServiceConnected() {
    instance = this; Bus.a11y.value = true
    wm = getSystemService(WINDOW_SERVICE) as WindowManager
    addOverlays(); observe()
  }
  private fun addOverlays() {
    val b = BubbleView(this); bubble = b
    val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
    lp.gravity = Gravity.TOP or Gravity.START; lp.x = 20; lp.y = 300
    runCatching { wm.addView(b, lp) }
    val c = CursorView(this); cursor = c
    val cp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
    runCatching { wm.addView(c, cp) }
  }
  private fun observe() {
    scope.launch { App.store.settings.collect { s -> lang = s.lang; lastSettings = s; bubble?.applySettings(s, wm); updateVis(s) } }
    scope.launch { Bus.bubbleHidden.collect { updateVis(null) } }
    scope.launch { Bus.cursor.collect { cursor?.set(it) } }
    scope.launch { Bus.clickFlash.collect { if (it > 0) cursor?.flash() } }
    scope.launch { Bus.lastGesture.collect { bubble?.setGesture(it) } }
    scope.launch { Bus.holdProgress.collect { bubble?.setProgress(it) } }
    scope.launch {
      combine(Bus.running, Bus.paused, Bus.hand, Bus.camState) { r, p, h, cs -> arrayOf(r, p, h, cs) }.collect {
        bubble?.setState(it[0] as Boolean, it[1] as Boolean, it[2] as Boolean, it[3] as String)
      }
    }
  }
  private fun updateVis(s: Settings?) {
    val show = (s?.bubble ?: lastSettings?.bubble ?: true) && !Bus.bubbleHidden.value
    bubble?.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
  }
  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      val p = event.packageName?.toString()
      if (!p.isNullOrEmpty()) Bus.activePkg.value = p
    }
  }
  override fun onInterrupt() {}
  override fun onUnbind(intent: Intent?): Boolean { cleanup(); return super.onUnbind(intent) }
  override fun onDestroy() { cleanup(); super.onDestroy() }
  private fun cleanup() {
    instance = null; Bus.a11y.value = false
    runCatching { bubble?.let { wm.removeView(it) } }; runCatching { cursor?.let { wm.removeView(it) } }
    bubble = null; cursor = null; scope.cancel()
  }
  private fun screenSize(): Pair<Int, Int> {
    return if (Build.VERSION.SDK_INT >= 30) { val b = wm.currentWindowMetrics.bounds; b.width() to b.height() }
    else { val dm = resources.displayMetrics; dm.widthPixels to dm.heightPixels }
  }
  private fun dispatch(path: Path, dur: Long) {
    val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, dur)).build()
    dispatchGesture(g, object : GestureResultCallback() {
      override fun onCancelled(gesture: GestureDescription?) { Bus.lastAction.value = "CANCELLED" }
    }, handler)
  }
  fun swipe(d: Dir, dur: Long) {
    val (w, h) = screenSize(); val p = Path()
    when (d) {
      Dir.UP -> { p.moveTo(w * 0.5f, h * 0.72f); p.lineTo(w * 0.5f, h * 0.28f) }
      Dir.DOWN -> { p.moveTo(w * 0.5f, h * 0.28f); p.lineTo(w * 0.5f, h * 0.72f) }
      Dir.LEFT -> { p.moveTo(w * 0.78f, h * 0.5f); p.lineTo(w * 0.22f, h * 0.5f) }
      Dir.RIGHT -> { p.moveTo(w * 0.22f, h * 0.5f); p.lineTo(w * 0.78f, h * 0.5f) }
    }
    dispatch(p, dur)
  }
  fun scroll(dy: Float) {
    val (w, h) = screenSize()
    val len = (kotlin.math.abs(dy) * 2.5f).coerceIn(0.12f, 0.4f)
    val p = Path()
    if (dy > 0) { p.moveTo(w * 0.5f, h * (0.5f - len / 2)); p.lineTo(w * 0.5f, h * (0.5f + len / 2)) }
    else { p.moveTo(w * 0.5f, h * (0.5f + len / 2)); p.lineTo(w * 0.5f, h * (0.5f - len / 2)) }
    dispatch(p, 220)
  }
  fun tap(x: Float, y: Float) {
    val (w, h) = screenSize(); val p = Path(); p.moveTo(w * x, h * y)
    dispatch(p, 60)
  }
  fun global(a: ActionId) {
    val code = when (a) {
      ActionId.BACK -> GLOBAL_ACTION_BACK
      ActionId.HOME -> GLOBAL_ACTION_HOME
      ActionId.RECENTS -> GLOBAL_ACTION_RECENTS
      ActionId.NOTIFS -> GLOBAL_ACTION_NOTIFICATIONS
      ActionId.SCREENSHOT -> if (Build.VERSION.SDK_INT >= 30) GLOBAL_ACTION_TAKE_SCREENSHOT else { toast(Loc.wrap(this, lang).getString(R.string.needs_android11)); return }
      else -> return
    }
    performGlobalAction(code)
  }
  fun haptic() { bubble?.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP) }
  fun openApp() { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
  fun toast(msg: String) { Toast.makeText(Loc.wrap(this, lang), msg, Toast.LENGTH_SHORT).show() }
  fun saveBubblePos(x: Int, y: Int) { scope.launch { val cur = App.store.settings.first(); App.store.setSettings(cur.copy(bubbleX = x, bubbleY = y)) } }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/a11y/Overlays.kt"] = r'''package com.abdul3ziz.aircontrol.a11y

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.data.Settings
import kotlin.math.abs

class BubbleView(private val ctx: Context) : View(ctx) {
  private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
  private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }
  private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.WHITE }
  private var sizePx = 160
  private var emoji = "✋"
  private var progress = 0f
  private var stateColor = Color.GRAY
  private var alphaF = 0.9f
  private val rect = RectF()
  private val detector: GestureDetector
  private var downX = 0f; private var downY = 0f; private var lpX = 0; private var lpY = 0; private var dragging = false
  init {
    isClickable = true
    detector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
      override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
        if (Bus.running.value) Bus.togglePause() else (ctx as? AirAccessibility)?.openApp()
        return true
      }
      override fun onLongPress(e: MotionEvent) { (ctx as? AirAccessibility)?.openApp() }
      override fun onDoubleTap(e: MotionEvent): Boolean { Bus.bubbleHidden.value = true; return true }
    })
  }
  fun applySettings(s: Settings, wm: WindowManager) {
    sizePx = (s.bubbleSize * resources.displayMetrics.density).toInt()
    alphaF = s.bubbleAlpha
    ring.strokeWidth = sizePx * 0.06f
    txt.textSize = sizePx * 0.42f
    val lp = layoutParams as? WindowManager.LayoutParams
    if (lp != null && !dragging) { lp.x = s.bubbleX; lp.y = s.bubbleY; runCatching { wm.updateViewLayout(this, lp) } }
    requestLayout(); invalidate()
  }
  fun setState(running: Boolean, paused: Boolean, hand: Boolean, cam: String) {
    stateColor = when {
      cam == "error" -> Color.parseColor("#E53935")
      !running -> Color.parseColor("#757575")
      paused -> Color.parseColor("#FB8C00")
      hand -> Color.parseColor("#43A047")
      else -> Color.parseColor("#1E88E5")
    }
    emoji = when { !running -> "✋"; paused -> "⏸"; hand -> "🖐"; else -> "👋" }
    invalidate()
  }
  fun setGesture(g: String) {
    if (g.isNotEmpty()) { emoji = gestureEmoji(g); invalidate(); postDelayed({ setState(Bus.running.value, Bus.paused.value, Bus.hand.value, Bus.camState.value) }, 900) }
  }
  private fun gestureEmoji(g: String) = when (g) {
    "SWIPE_UP" -> "⬆"; "SWIPE_DOWN" -> "⬇"; "SWIPE_LEFT" -> "⬅"; "SWIPE_RIGHT" -> "➡"
    "PALM" -> "🖐"; "FIST" -> "✊"; "THUMB_UP" -> "👍"; "THUMB_DOWN" -> "👎"
    "PINCH" -> "🤏"; "TWO" -> "✌"; "INDEX" -> "☝"; else -> "✋"
  }
  fun setProgress(p: Float) { progress = p; invalidate() }
  override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) { setMeasuredDimension(sizePx, sizePx) }
  override fun onDraw(canvas: Canvas) {
    val c = sizePx / 2f; val r = c - ring.strokeWidth
    bg.color = stateColor; bg.alpha = (alphaF * 255).toInt()
    canvas.drawCircle(c, c, r, bg)
    if (progress > 0f) {
      rect.set(ring.strokeWidth, ring.strokeWidth, sizePx - ring.strokeWidth, sizePx - ring.strokeWidth)
      canvas.drawArc(rect, -90f, 360f * progress, false, ring)
    }
    val fy = c - (txt.descent() + txt.ascent()) / 2f
    canvas.drawText(emoji, c, fy, txt)
  }
  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    detector.onTouchEvent(event)
    val lp = layoutParams as? WindowManager.LayoutParams ?: return true
    when (event.action) {
      MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; lpX = lp.x; lpY = lp.y; dragging = false }
      MotionEvent.ACTION_MOVE -> {
        val dx = event.rawX - downX; val dy = event.rawY - downY
        if (abs(dx) > 12 || abs(dy) > 12) dragging = true
        if (dragging) {
          lp.x = lpX + dx.toInt(); lp.y = lpY + dy.toInt()
          runCatching { (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(this, lp) }
        }
      }
      MotionEvent.ACTION_UP -> { if (dragging) { (ctx as? AirAccessibility)?.saveBubblePos(lp.x, lp.y); performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }; dragging = false }
    }
    return true
  }
}

class CursorView(ctx: Context) : View(ctx) {
  private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#43A047") }
  private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.WHITE }
  private val flashP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.parseColor("#FFC107") }
  private var pos: Triple<Float, Float, Boolean>? = null
  private var flashUntil = 0L
  fun set(c: Triple<Float, Float, Boolean>?) { pos = c; invalidate() }
  fun flash() { flashUntil = SystemClock.uptimeMillis() + 260; invalidate() }
  override fun onDraw(canvas: Canvas) {
    val p = pos ?: return
    if (!p.third) return
    val x = p.first * width; val y = p.second * height
    canvas.drawCircle(x, y, 16f, dot)
    canvas.drawCircle(x, y, 24f, ring)
    val now = SystemClock.uptimeMillis()
    if (now < flashUntil) {
      val f = 1f - (flashUntil - now) / 260f
      flashP.alpha = (255 * (1f - f)).toInt()
      canvas.drawCircle(x, y, 24f + 60f * f, flashP)
      postInvalidateOnAnimation()
    }
  }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/service/AirService.kt"] = r'''package com.abdul3ziz.aircontrol.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.a11y.AirAccessibility
import com.abdul3ziz.aircontrol.camera.CamController
import com.abdul3ziz.aircontrol.camera.HandEngine
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.core.Loc
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.data.Defaults
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.GestureId
import com.abdul3ziz.aircontrol.data.Profile
import com.abdul3ziz.aircontrol.data.Recorder
import com.abdul3ziz.aircontrol.data.Settings
import com.abdul3ziz.aircontrol.gestures.Dir
import com.abdul3ziz.aircontrol.gestures.Ev
import com.abdul3ziz.aircontrol.gestures.GestureConfig
import com.abdul3ziz.aircontrol.gestures.GestureEngine
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.HandMath
import com.abdul3ziz.aircontrol.gestures.Pose
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AirService : Service() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var jobs = listOf<Job>()
  private val handler = Handler(Looper.getMainLooper())
  private var cam: CamController? = null
  private var hand: HandEngine? = null
  private var engine: GestureEngine? = null
  private var cfgNow = Settings()
  private var profiles = listOf<Profile>()
  private var cameraOn = false
  private var screenOn = true
  private var camKey = ""
  private var lctx: Context = this
  private var fpsCount = 0
  private var fpsT = 0L
  private var lastNotif = ""
  override fun onBind(intent: Intent?): IBinder? = null
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      "STOP" -> { stopAll(); return START_NOT_STICKY }
      "PAUSE" -> { Bus.togglePause(); updateNotif(); return START_NOT_STICKY }
      "BUBBLE" -> { Bus.bubbleHidden.value = !Bus.bubbleHidden.value; return START_NOT_STICKY }
      else -> if (!Bus.running.value) startAll()
    }
    return START_NOT_STICKY
  }
  private fun startAll() {
    Bus.running.value = true; Bus.paused.value = false
    lctx = Loc.wrap(this, cfgNow.lang)
    val ch = NotificationChannel("air", lctx.getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW)
    (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    try {
      ServiceCompat.startForeground(this, 1, buildNotif(), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0)
    } catch (e: Exception) { Bus.running.value = false; stopSelf(); return }
    val f = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) }
    registerReceiver(screenRx, f)
    jobs = listOf(
      scope.launch { App.store.settings.collect { onSettings(it) } },
      scope.launch { App.store.profiles.collect { profiles = it; maybeCamera() } },
      scope.launch { Bus.paused.collect { maybeCamera(); updateNotif() } },
      scope.launch { Bus.activePkg.collect { maybeCamera(); updateNotif() } },
      scope.launch { Bus.debugOpen.collect { maybeCamera() } },
      scope.launch { Bus.previewProvider.collect { cam?.setPreview(it) } }
    )
    maybeCamera()
  }
  private fun onSettings(s: Settings) {
    val prev = cfgNow; cfgNow = s
    lctx = Loc.wrap(this, s.lang)
    engine = GestureEngine(cfgFrom(s))
    if (cameraOn && camKey(s) != camKey) { stopCamera(); startCamera() }
    if (prev.lang != s.lang) updateNotif()
    maybeCamera()
  }
  private fun cfgFrom(s: Settings) = GestureConfig(
    swipeMinDist = s.swipeDist, swipeMinVel = s.swipeVel, holdMs = s.holdMs.toLong(), cooldownMs = s.cooldownMs.toLong(),
    pinchClose = s.pinchClose, activeFps = s.activeFps, idleFps = s.idleFps, handMin = s.handMin, handMax = s.handMax,
    scrollStep = s.scrollStep, deadZone = s.deadZone, cursorMc = s.cursorMc)
  private fun camKey(s: Settings) = "${s.resW}x${s.resH}|${s.lowLight}|${s.gpu}|${s.mirror}|${s.sensitivity}|${Bus.debugOpen.value}"
  private fun activeProfile(): Profile? {
    val pkg = Bus.activePkg.value
    val p = profiles.firstOrNull { it.enabled && it.packages.contains(pkg) }
    Bus.activeProfile.value = p?.name ?: ""
    return p ?: if (!cfgNow.onlySelected) profiles.firstOrNull { it.id == "general" } else null
  }
  private fun maybeCamera() {
    val want = Bus.running.value && !Bus.paused.value && screenOn && (Bus.debugOpen.value || activeProfile() != null)
    val key = camKey(cfgNow)
    if (want && !cameraOn) startCamera()
    else if (!want && cameraOn) stopCamera()
    else if (want && cameraOn && key != camKey) { stopCamera(); startCamera() }
    Bus.camState.value = when { !Bus.running.value -> "off"; cameraOn -> "active"; else -> "idle" }
    updateNotif()
  }
  private fun startCamera() {
    val s = cfgNow
    engine = GestureEngine(cfgFrom(s))
    hand = HandEngine(this, s.gpu, s.sensitivity, s.mirror) { f -> handler.post { process(f) } }
    cam = CamController(this).apply {
      onFrame = { bmp, ts -> hand?.send(bmp, ts); tickFps() }
      onError = { msg -> Bus.camState.value = "error"; Bus.lastAction.value = msg; handler.postDelayed({ if (cameraOn && Bus.camState.value == "error") { stopCamera(); startCamera() } }, 4000) }
      minGapMs = 1000L / s.activeFps
      start(s.resW, s.resH, s.lowLight, Bus.debugOpen.value)
    }
    cam?.setPreview(Bus.previewProvider.value)
    cameraOn = true; camKey = camKey(s)
  }
  private fun stopCamera() {
    cam?.stop(); hand?.close(); cam = null; hand = null; cameraOn = false
    Bus.hand.value = false; Bus.frame.value = null; Bus.cursor.value = null; Bus.fps.value = 0
  }
  private fun tickFps() {
    fpsCount++
    val now = SystemClock.uptimeMillis()
    if (fpsT == 0L) fpsT = now
    if (now - fpsT >= 1000) { Bus.fps.value = fpsCount; fpsCount = 0; fpsT = now }
  }
  private fun process(f: HandFrame?) {
    val s = cfgNow
    var ff = f
    if (ff != null && s.hand != "any") {
      if (s.hand == "right" && !ff.right) ff = null
      if (s.hand == "left" && ff.right) ff = null
    }
    val t = SystemClock.uptimeMillis()
    val evs = engine?.update(t, ff) ?: emptyList()
    Bus.hand.value = ff != null
    Bus.frame.value = ff
    Bus.pose.value = engine?.lastPose?.name ?: ""
    Bus.holdProgress.value = engine?.holdProgress ?: 0f
    if (ff != null) {
      Bus.pinch.value = HandMath.pinchDist(ff); Bus.handSize.value = HandMath.size(ff)
      if (Recorder.recording.value) Recorder.write(ff)
    }
    cam?.minGapMs = 1000L / (engine?.fpsNow ?: s.activeFps)
    for (ev in evs) dispatch(ev)
  }
  private fun act(prof: Profile, g: GestureId): ActionId =
    runCatching { ActionId.valueOf(prof.map[g.name] ?: Defaults.map[g.name] ?: "NONE") }.getOrDefault(ActionId.NONE)
  private fun dispatch(ev: Ev) {
    val prof = activeProfile() ?: return
    when (ev) {
      is Ev.Swipe -> {
        val g = when (ev.d) { Dir.UP -> GestureId.SWIPE_UP; Dir.DOWN -> GestureId.SWIPE_DOWN; Dir.LEFT -> GestureId.SWIPE_LEFT; Dir.RIGHT -> GestureId.SWIPE_RIGHT }
        runAct(act(prof, g), g, prof)
      }
      is Ev.Hold -> {
        val g = when (ev.p) { Pose.PALM -> GestureId.PALM; Pose.FIST -> GestureId.FIST; Pose.THUMB_UP -> GestureId.THUMB_UP; Pose.THUMB_DOWN -> GestureId.THUMB_DOWN; else -> return }
        runAct(act(prof, g), g, prof)
      }
      is Ev.Pointer -> if (act(prof, GestureId.INDEX) == ActionId.CURSOR) Bus.cursor.value = Triple(ev.x, ev.y, true)
      is Ev.Click -> if (act(prof, GestureId.PINCH) == ActionId.CLICK) {
        Exec.tap(ev.x, ev.y); Bus.clickFlash.value = SystemClock.uptimeMillis(); log(GestureId.PINCH, ActionId.CLICK)
      }
      is Ev.Scroll -> if (act(prof, GestureId.TWO) == ActionId.SCROLL) { Exec.scroll(ev.dy); log(GestureId.TWO, ActionId.SCROLL) }
      Ev.Lost -> Bus.cursor.value = null
    }
  }
  private fun runAct(a: ActionId, g: GestureId, prof: Profile) {
    when (a) {
      ActionId.NEXT_VIDEO -> Exec.swipe(Dir.UP)
      ActionId.PREV_VIDEO -> Exec.swipe(Dir.DOWN)
      ActionId.SWIPE_LEFT -> Exec.swipe(Dir.LEFT)
      ActionId.SWIPE_RIGHT -> Exec.swipe(Dir.RIGHT)
      ActionId.PAUSE -> Exec.media(false, prof.mediaTapFallback)
      ActionId.PLAY -> Exec.media(true, prof.mediaTapFallback)
      ActionId.TOGGLE_PLAY -> Exec.media(null, prof.mediaTapFallback)
      ActionId.VOL_UP -> Exec.volume(true)
      ActionId.VOL_DOWN -> Exec.volume(false)
      ActionId.BACK, ActionId.HOME, ActionId.RECENTS, ActionId.NOTIFS, ActionId.SCREENSHOT -> Exec.global(a)
      ActionId.TAP_CENTER -> Exec.tapCenter()
      else -> {}
    }
    if (a != ActionId.NONE) {
      log(g, a); Bus.lastGesture.value = g.name; Bus.lastAction.value = a.name
      if (cfgNow.haptics) AirAccessibility.instance?.haptic()
    }
  }
  private fun log(g: GestureId, a: ActionId) { EventLog.add(g.name, a.name, Bus.activePkg.value) }
  private val screenRx = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      when (intent?.action) {
        Intent.ACTION_SCREEN_OFF -> { screenOn = false; if (cameraOn) stopCamera(); updateNotif() }
        Intent.ACTION_USER_PRESENT -> { screenOn = true; maybeCamera() }
      }
    }
  }
  private fun notifText(): String {
    val s = when { !Bus.running.value -> R.string.notif_stopped; Bus.paused.value -> R.string.notif_paused; Bus.camState.value == "error" -> R.string.notif_error; cameraOn -> R.string.notif_active; else -> R.string.notif_idle }
    val prof = Bus.activeProfile.value
    return lctx.getString(s) + if (prof.isNotEmpty()) " · " + prof else ""
  }
  private fun buildNotif(): android.app.Notification {
    val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun act(code: Int, action: String, title: String, icon: Int) =
      NotificationCompat.Action(icon, title, PendingIntent.getService(this, code, Intent(this, AirService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    return NotificationCompat.Builder(this, "air")
      .setSmallIcon(R.drawable.ic_stat)
      .setContentTitle(lctx.getString(R.string.app_name))
      .setContentText(notifText())
      .setContentIntent(pi)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .addAction(act(1, "STOP", lctx.getString(R.string.stop), android.R.drawable.ic_menu_close_clear_cancel))
      .addAction(act(2, "PAUSE", lctx.getString(if (Bus.paused.value) R.string.resume else R.string.pause), android.R.drawable.ic_media_pause))
      .addAction(act(3, "BUBBLE", lctx.getString(R.string.bubble_toggle), android.R.drawable.ic_menu_view))
      .build()
  }
  private fun updateNotif() {
    if (!Bus.running.value) return
    val txt = notifText()
    if (txt == lastNotif) return
    lastNotif = txt
    runCatching { NotificationManagerCompat.from(this).notify(1, buildNotif()) }
  }
  private fun stopAll() {
    jobs.forEach { it.cancel() }; jobs = listOf()
    handler.removeCallbacksAndMessages(null)
    stopCamera()
    runCatching { unregisterReceiver(screenRx) }
    Recorder.stop()
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    Bus.running.value = false; Bus.paused.value = false; Bus.camState.value = "off"; Bus.cursor.value = null
    lastNotif = ""
    stopSelf()
  }
  override fun onDestroy() { if (Bus.running.value) stopAll(); super.onDestroy() }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/AirApp.kt"] = r'''package com.abdul3ziz.aircontrol

import android.app.Application
import android.content.Context
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.Store

class AirApp : Application() {
  override fun onCreate() { super.onCreate(); App.init(this) }
}

object App {
  lateinit var ctx: Context
  lateinit var store: Store
  fun init(c: Context) { ctx = c.applicationContext; store = Store(ctx); EventLog.init(ctx) }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/MainActivity.kt"] = r'''package com.abdul3ziz.aircontrol

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.abdul3ziz.aircontrol.service.AirService
import com.abdul3ziz.aircontrol.ui.AirTheme
import com.abdul3ziz.aircontrol.ui.AppHost

class MainActivity : AppCompatActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (AppCompatDelegate.getApplicationLocales().isEmpty) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
    enableEdgeToEdge()
    setContent { AirTheme { AppHost() } }
  }
  fun startAir() { ContextCompat.startForegroundService(this, Intent(this, AirService::class.java)) }
  fun stopAir() { startService(Intent(this, AirService::class.java).setAction("STOP")) }
}
'''
