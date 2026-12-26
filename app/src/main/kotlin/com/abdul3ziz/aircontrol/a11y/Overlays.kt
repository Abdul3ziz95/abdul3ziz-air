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
import com.abdul3ziz.aircontrol.gestures.HandArt
import kotlin.math.abs

class BubbleView(private val ctx: Context) : View(ctx) {
  private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
  private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }
  private val art = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
  private val path = android.graphics.Path()
  private var paused = false
  private var shown: String? = null
  private var sizePx = 160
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
    this.paused = paused
    invalidate()
  }
  private val hideGesture = Runnable { shown = null; invalidate() }
  fun setGesture(g: String) {
    if (g.isNotEmpty()) { removeCallbacks(hideGesture); shown = g; invalidate(); postDelayed(hideGesture, 600) }
  }
  private fun drawArt(canvas: Canvas) {
    val scale = sizePx * 0.66f / 100f
    canvas.save(); canvas.translate(sizePx * 0.17f, sizePx * 0.17f); canvas.scale(scale, scale)
    for (l in HandArt.frame(shown ?: "OPEN", 0.5f).lines) {
      path.reset(); path.moveTo(l.pts[0], l.pts[1])
      for (i in 2 until l.pts.size step 2) path.lineTo(l.pts[i], l.pts[i + 1])
      if (l.fill) path.close()
      art.color = if (l.accent) Color.parseColor("#FFD54F") else Color.WHITE
      art.style = if (l.fill) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
      art.strokeWidth = l.width
      canvas.drawPath(path, art)
    }
    canvas.restore()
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
    if (paused) {
      art.style = Paint.Style.FILL; art.color = Color.WHITE
      canvas.drawRoundRect(c - r * 0.35f, c - r * 0.4f, c - r * 0.1f, c + r * 0.4f, 8f, 8f, art)
      canvas.drawRoundRect(c + r * 0.1f, c - r * 0.4f, c + r * 0.35f, c + r * 0.4f, 8f, 8f, art)
    } else drawArt(canvas)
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

class CursorView(ctx: Context, private val screen: () -> Pair<Int, Int>) : View(ctx) {
  private val origin = IntArray(2)
  private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#43A047") }
  private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.WHITE }
  private val flashP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.parseColor("#FFC107") }
  private var pos: Triple<Float, Float, Boolean>? = null
  private var flashUntil = 0L
  private var drawX = -1f; private var drawY = -1f; private var drawT = 0L
  fun set(c: Triple<Float, Float, Boolean>?) { pos = c; if (c == null) drawX = -1f; invalidate() }
  fun flash() { flashUntil = SystemClock.uptimeMillis() + 450; invalidate() }
  override fun onDraw(canvas: Canvas) {
    val p = pos ?: return
    if (!p.third) return
    // Drawn in screen coordinates, the same ones the click uses, whatever the status bar or notch.
    getLocationOnScreen(origin)
    val (sw, sh) = screen()
    // Glide between camera results, which arrive slower than the screen refreshes.
    val time = SystemClock.uptimeMillis()
    val step = if (drawX < 0f) 1f else 1f - kotlin.math.exp(-(time - drawT).coerceIn(0, 100) / 30f)
    if (drawX < 0f) { drawX = p.first; drawY = p.second } else { drawX += (p.first - drawX) * step; drawY += (p.second - drawY) * step }
    drawT = time
    if (abs(p.first - drawX) + abs(p.second - drawY) > 0.001f) postInvalidateOnAnimation()
    val x = drawX * sw - origin[0]; val y = drawY * sh - origin[1]
    val u = resources.displayMetrics.density
    ring.strokeWidth = 2.5f * u; flashP.strokeWidth = 4f * u
    canvas.drawCircle(x, y, 7f * u, dot)
    canvas.drawCircle(x, y, 12f * u, ring)
    val now = SystemClock.uptimeMillis()
    if (now < flashUntil) {
      val f = 1f - (flashUntil - now) / 450f
      flashP.alpha = (255 * (1f - f)).toInt()
      canvas.drawCircle(x, y, 12f * u + 34f * u * f, flashP)
      flashP.style = Paint.Style.FILL; flashP.alpha = (120 * (1f - f)).toInt()
      canvas.drawCircle(x, y, 18f * u, flashP); flashP.style = Paint.Style.STROKE
      postInvalidateOnAnimation()
    }
  }
}
