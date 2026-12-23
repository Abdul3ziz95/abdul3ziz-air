package com.abdul3ziz.aircontrol.a11y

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
    "PINCH" -> "🤏"; "TOUCH_MIDDLE", "TOUCH_RING", "TOUCH_PINKY" -> "👌"; "FACE" -> "😀"; "TWO" -> "✌"; "INDEX" -> "☝"; else -> "✋"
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
