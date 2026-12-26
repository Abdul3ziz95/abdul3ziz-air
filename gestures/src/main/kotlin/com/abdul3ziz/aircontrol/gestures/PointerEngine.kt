package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Moves the cursor like a touchpad: by how far the fingertip travels measured in hand sizes, so the
 * effort is the same near or far, and quick movements travel further than slow ones.
 */
class PointerEngine(private val cfg: GestureConfig) {
  private val filt = OneEuro2(cfg.cursorMc, cfg.cursorBeta)
  private var cx = 0.5f; private var cy = 0.5f; private var shown = false
  private var lastX = 0f; private var lastY = 0f; private var lastT = -1L
  private val hist = ArrayDeque<Triple<Long, Float, Float>>()
  private var anchorY = -1f; private var lastDir = 0; private var lastScrollT = -1L

  /**
   * [x] and [y] are the fingertip in frame-height units, [size] the visible hand size, [shot] the
   * camera time of the picture and [precision] below 1 slows the cursor while a click is being made.
   */
  fun move(t: Long, x: Float, y: Float, size: Float, shot: Long = t, precision: Float = 1f): List<Ev> {
    // A distant hand moves little in the picture; filter it on the same footing as a near one.
    val k = (size / 0.12f).coerceIn(0.35f, 1f)
    val (sx, sy) = filt.f(x / k, y / k, shot)
    val fx = sx * k; val fy = sy * k
    if (lastT >= 0 && shot > lastT) {
      val dx = fx - lastX; val dy = fy - lastY
      val speed = hypot(dx, dy) / size / ((shot - lastT) / 1000f)
      // Nearly still: damp the tremor. Fast: travel further.
      val gain = precision * (speed / cfg.stillSpeed).coerceAtMost(1f) * (0.75f + 0.35f * speed).coerceAtMost(1.9f)
      cx = (cx + dx * gain / (size * cfg.reachX).coerceIn(0.06f, 0.4f)).coerceIn(0f, 1f)
      cy = (cy + dy * gain / (size * cfg.reachY).coerceIn(0.08f, 0.5f)).coerceIn(0f, 1f)
    }
    lastX = fx; lastY = fy; lastT = shot; shown = true
    hist.addLast(Triple(t, cx, cy)); while (hist.isNotEmpty() && t - hist.first().first > 400) hist.removeFirst()
    return listOf(Ev.Pointer(cx, cy))
  }

  /** Where the cursor was before the fingers started closing. */
  fun positionBefore(t: Long): Pair<Float, Float> {
    val p = hist.lastOrNull { it.first <= t - cfg.clickRollbackMs } ?: hist.firstOrNull()
    return (p?.second ?: cx) to (p?.third ?: cy)
  }
  /** Keeps the cursor exactly on a point, for the whole time the fingers touch. */
  fun pin(x: Float, y: Float) { cx = x; cy = y; hist.clear(); filt.reset(); lastT = -1 }
  fun current(): Ev = Ev.Pointer(cx, cy)
  val visible get() = shown
  fun scroll(t: Long, py: Float, step: Float = cfg.scrollStep): List<Ev> {
    if (anchorY < 0) { anchorY = py; return emptyList() }
    val dy = py - anchorY
    if (abs(dy) >= step) {
      val dir = if (dy > 0) 1 else -1
      val opp = lastDir != 0 && dir != lastDir && t - lastScrollT < cfg.scrollOppMs
      anchorY = py
      if (!opp) { lastDir = dir; lastScrollT = t; return listOf(Ev.Scroll(dy)) }
    }
    return emptyList()
  }
  /** The cursor keeps its place, so pointing again continues from there. */
  fun release() { shown = false; filt.reset(); hist.clear(); anchorY = -1f; lastT = -1 }
}
