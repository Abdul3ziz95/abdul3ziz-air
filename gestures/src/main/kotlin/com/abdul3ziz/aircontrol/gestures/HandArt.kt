package com.abdul3ziz.aircontrol.gestures

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Animated gesture drawings in a 100x100 box, shared by the screens and the floating button. */
object HandArt {
  class Line(val pts: FloatArray, val width: Float, val accent: Boolean, val fill: Boolean = false)
  class Dot(val x: Float, val y: Float, val r: Float, val alpha: Float, val ring: Boolean, val sweep: Float = 360f)

  class Art(val lines: List<Line>, val dots: List<Dot>)

  private val MCP = arrayOf(38f to 56f, 49f to 53f, 60f to 55f, 70f to 60f)
  private val TIP = arrayOf(32f to 22f, 49f to 15f, 65f to 20f, 80f to 34f)
  private val MEET = arrayOf(27f to 47f, 36f to 49f, 44f to 56f, 52f to 63f)
  private val PALM = floatArrayOf(38f, 56f, 49f, 53f, 60f, 55f, 70f, 60f, 67f, 80f, 58f, 89f, 44f, 89f, 36f, 76f)

  private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
  private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }
  /** 0 -> 1, hold, back to 0 over one loop. */
  private fun pulse(p: Float) = when { p < 0.35f -> smooth(p / 0.35f); p < 0.7f -> 1f; else -> smooth((1f - p) / 0.3f) }

  private fun hand(curl: FloatArray, touch: Int = -1, a: Float = 0f, thumbUp: Float = 0f, thumbIn: Float = 0f): MutableList<Line> {
    val out = mutableListOf(Line(PALM, 10f, false, true))
    for (i in 0..3) {
      val (mx, my) = MCP[i]; val (tx, ty) = TIP[i]
      var px = mix((mx + tx) / 2, mx, curl[i]); var py = mix((my + ty) / 2, my - 7f, curl[i])
      var ex = mix(tx, mx + 1f, curl[i]); var ey = mix(ty, my + 11f, curl[i])
      if (i == touch) {
        val (qx, qy) = MEET[i]
        px = mix(px, (mx + qx) / 2 - 2f, a); py = mix(py, qy - 13f, a)
        ex = mix(ex, qx, a); ey = mix(ey, qy, a)
      }
      out.add(Line(floatArrayOf(mx, my, px, py, ex, ey), 9.5f, i == touch))
    }
    var bx = 27f; var by = 68f; var tx = 17f; var ty = 57f
    bx = mix(bx, 37f, thumbIn); by = mix(by, 66f, thumbIn); tx = mix(tx, 52f, thumbIn); ty = mix(ty, 65f, thumbIn)
    bx = mix(bx, 33f, thumbUp); by = mix(by, 50f, thumbUp); tx = mix(tx, 31f, thumbUp); ty = mix(ty, 30f, thumbUp)
    if (touch >= 0) {
      val (qx, qy) = MEET[touch]
      bx = mix(bx, (36f + qx) / 2 - 8f, a); by = mix(by, (74f + qy) / 2 + 3f, a); tx = mix(tx, qx, a); ty = mix(ty, qy, a)
    }
    out.add(Line(floatArrayOf(40f, 77f, bx, by, tx, ty), 11f, touch >= 0 || thumbUp > 0f))
    return out
  }

  private fun move(l: List<Line>, dx: Float, dy: Float, s: Float, flip: Boolean = false) = l.map {
    val p = FloatArray(it.pts.size) { i ->
      if (i % 2 == 0) 50f + (it.pts[i] - 50f) * s + dx
      else 50f + ((if (flip) 100f - it.pts[i] else it.pts[i]) - 50f) * s + dy
    }
    Line(p, it.width * s, it.accent, it.fill)
  }

  private fun ripple(x: Float, y: Float, k: Float): List<Dot> =
    if (k <= 0f || k >= 1f) emptyList() else listOf(Dot(x, y, 4f + 16f * k, 1f - k, true))

  private fun arrow(x0: Float, y0: Float, x1: Float, y1: Float): List<Line> {
    val dx = x1 - x0; val dy = y1 - y0; val n = kotlin.math.hypot(dx, dy); val ux = dx / n; val uy = dy / n
    return listOf(Line(floatArrayOf(x0, y0, x1, y1), 4f, true),
      Line(floatArrayOf(x1 - 7 * ux - 6 * uy, y1 - 7 * uy + 6 * ux, x1, y1, x1 - 7 * ux + 6 * uy, y1 - 7 * uy - 6 * ux), 4f, true))
  }

  private val OPEN = floatArrayOf(0f, 0f, 0f, 0f)
  private val SHUT = floatArrayOf(1f, 1f, 1f, 1f)
  private val POINT = floatArrayOf(0f, 1f, 1f, 1f)

  private fun touching(i: Int, p: Float, rest: FloatArray = OPEN): Art {
    val a = pulse(p)
    return Art(hand(rest, i, a), ripple(MEET[i].first, MEET[i].second, (p - 0.35f) / 0.35f))
  }

  /** Side view: four fingers fold into four bars and the thumb alone stands up (or down). */
  private fun thumb(p: Float, down: Boolean): Art {
    val a = smooth(p / 0.45f)
    val end = mix(94f, 76f, a)
    val l = mutableListOf(Line(floatArrayOf(30f, 56f, 44f, 52f, 54f, 52f, 54f, 89f, 42f, 89f, 30f, 80f), 8f, false, true))
    for (i in 0..3) { val y = 55f + i * 11f; l.add(Line(floatArrayOf(52f, y, end - i * 2f, y), 8.5f, false)) }
    l.add(Line(floatArrayOf(36f, 62f, 35f, 40f, 38f, 16f), 13f, true))
    l.addAll(arrow(15f, 50f, 15f, 20f))
    val art = Art(l, emptyList())
    return if (down) Art(move(art.lines, 0f, 0f, 1f, true), emptyList()) else art
  }

  private fun face(p: Float): Art {
    val a = pulse(p); val n = 32
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float) = FloatArray((n + 1) * 2) { i ->
      val t = (i / 2) * 2f * PI.toFloat() / n
      if (i % 2 == 0) cx + rx * cos(t) else cy + ry * sin(t)
    }
    return Art(listOf(Line(oval(50f, 50f, 34f, 38f), 4.5f, false), Line(oval(37f, 40f, 2f, 2f), 5f, false),
      Line(oval(63f, 40f, 2f, 2f), 5f, false), Line(oval(50f, 66f, 11f + a, 2f + 11f * a), 4.5f, true)), ripple(50f, 66f, (p - 0.35f) / 0.35f))
  }

  /** key is a gesture id, or CLICK for the cursor click. p runs from 0 to 1. */
  fun frame(key: String, p: Float): Art {
    val travel = smooth((p - 0.15f) / 0.6f) * 28f - 14f
    return when (key) {
      "PINCH" -> touching(0, p)
      "TOUCH_MIDDLE" -> touching(1, p)
      "TOUCH_RING" -> touching(2, p)
      "TOUCH_PINKY" -> touching(3, p)
      "CLICK" -> touching(0, p, floatArrayOf(0f, 1f, 1f, 1f))
      "FACE" -> face(p)
      "SWIPE_UP" -> Art(move(hand(OPEN), 6f, -travel * 0.8f, 0.72f) + arrow(12f, 68f, 12f, 28f), emptyList())
      "SWIPE_DOWN" -> Art(move(hand(OPEN), 6f, travel * 0.8f, 0.72f) + arrow(12f, 28f, 12f, 68f), emptyList())
      "SWIPE_LEFT" -> Art(move(hand(OPEN), -travel, -8f, 0.7f) + arrow(72f, 90f, 28f, 90f), emptyList())
      "SWIPE_RIGHT" -> Art(move(hand(OPEN), travel, -8f, 0.7f) + arrow(28f, 90f, 72f, 90f), emptyList())
      "FIST" -> { val a = pulse(p); Art(hand(floatArrayOf(a, a, a, a), thumbIn = a), emptyList()) }
      "THUMB_UP" -> thumb(p, false)
      "THUMB_DOWN" -> thumb(p, true)
      "INDEX" -> {
        val t = p * 2f * PI.toFloat(); val dx = 9f * cos(t); val dy = 5f * sin(t)
        Art(move(hand(POINT), dx, 8f + dy, 0.82f), listOf(Dot(35f + dx, 24f + dy, 5f, 1f, false), Dot(35f + dx, 24f + dy, 9f, 0.5f, true)))
      }
      "TWO" -> Art(move(hand(floatArrayOf(0f, 0f, 1f, 1f)), 6f, sin(p * 2f * PI.toFloat()) * 9f, 0.78f) + arrow(12f, 50f, 12f, 24f) + arrow(12f, 58f, 12f, 84f), emptyList())
      else -> Art(hand(OPEN), emptyList())
    }
  }
}
