package com.abdul3ziz.aircontrol.a11y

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
  private var capturing = false
  override fun onServiceConnected() {
    instance = this; Bus.a11y.value = true
    wm = getSystemService(WINDOW_SERVICE) as WindowManager
    addOverlays(); observe()
  }
  private fun addOverlays() {
    val b = BubbleView(this); bubble = b
    b.visibility = android.view.View.GONE
    val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
    lp.gravity = Gravity.TOP or Gravity.START; lp.x = 20; lp.y = 300
    runCatching { wm.addView(b, lp) }
    val c = CursorView(this) { screenSize() }; cursor = c
    val cp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
    runCatching { wm.addView(c, cp) }
  }
  private fun observe() {
    scope.launch { App.store.settings.collect { s -> lang = s.lang; lastSettings = s; bubble?.applySettings(s, wm); updateVis(s) } }
    scope.launch { Bus.bubbleHidden.collect { updateVis(null) } }
    scope.launch { Bus.running.collect { updateVis(null) } }
    scope.launch { Bus.cursor.collect { cursor?.set(it) } }
    scope.launch { Bus.clickFlash.collect { if (it > 0) cursor?.flash() } }
    scope.launch { Bus.lastGesture.collect { bubble?.setGesture(it) } }
    scope.launch { Bus.holdProgress.collect { bubble?.setProgress(it) } }
    scope.launch {
      combine(Bus.running, Bus.paused, Bus.hand, Bus.camState) { r, p, h, cs -> arrayOf<Any>(r, p, h, cs) }.collect {
        bubble?.setState(it[0] as Boolean, it[1] as Boolean, it[2] as Boolean, it[3] as String)
      }
    }
  }
  private fun updateVis(s: Settings?) {
    val show = (s?.bubbleOn ?: lastSettings?.bubbleOn ?: false) && !Bus.bubbleHidden.value && Bus.running.value && !capturing
    bubble?.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
  }
  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      val p = event.packageName?.toString()
      if (!p.isNullOrEmpty() && !isTransient(p, event.className?.toString())) Bus.activePkg.value = p
    }
  }
  private fun isTransient(pkg: String, cls: String?): Boolean {
    if (pkg == "com.android.systemui" || pkg == "android") return true
    if (pkg == packageName) return cls?.endsWith("MainActivity") != true
    val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
    return imm.enabledInputMethodList.any { it.packageName == pkg }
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
    val (w, h) = screenSize(); val p = Path(); p.moveTo((w * x).coerceIn(1f, w - 1f), (h * y).coerceIn(1f, h - 1f))
    dispatch(p, 40)
  }
  fun doubleTap(x: Float, y: Float) {
    val (w, h) = screenSize(); val p = Path(); p.moveTo(w * x, h * y)
    val g = GestureDescription.Builder()
      .addStroke(GestureDescription.StrokeDescription(p, 0, 50))
      .addStroke(GestureDescription.StrokeDescription(p, 150, 50)).build()
    dispatchGesture(g, null, handler)
  }
  fun global(a: ActionId) {
    val code = when (a) {
      ActionId.BACK -> GLOBAL_ACTION_BACK
      ActionId.HOME -> GLOBAL_ACTION_HOME
      ActionId.RECENTS -> GLOBAL_ACTION_RECENTS
      ActionId.NOTIFS -> GLOBAL_ACTION_NOTIFICATIONS
      ActionId.SCREENSHOT -> { if (Build.VERSION.SDK_INT >= 30) screenshot() else toast(Loc.wrap(this, lang).getString(R.string.needs_android11)); return }
      else -> return
    }
    performGlobalAction(code)
  }
  /** Takes the floating button and cursor off the screen so they are not in the picture. */
  private fun screenshot() {
    if (capturing) return
    capturing = true
    updateVis(null); cursor?.visibility = android.view.View.INVISIBLE
    // Give the system a few frames to redraw without them before capturing.
    handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }, 180)
    handler.postDelayed({ capturing = false; updateVis(null); cursor?.visibility = android.view.View.VISIBLE }, 1100)
  }
  fun haptic() { bubble?.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP) }
  fun openApp() { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
  fun toast(msg: String) { Toast.makeText(Loc.wrap(this, lang), msg, Toast.LENGTH_SHORT).show() }
  fun saveBubblePos(x: Int, y: Int) { scope.launch { val cur = App.store.settings.first(); App.store.setSettings(cur.copy(bubbleX = x, bubbleY = y)) } }
}
