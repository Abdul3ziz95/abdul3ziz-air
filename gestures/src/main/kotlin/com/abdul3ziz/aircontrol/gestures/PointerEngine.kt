package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class PointerEngine(private val cfg: GestureConfig) {
  private val filt = OneEuro2(cfg.cursorMc, cfg.cursorBeta)
  private var cx = 0.5f; private var cy = 0.5f; private var shown = false
  private val hist = ArrayDeque<Triple<Long, Float, Float>>()
  private var anchorY = -1f; private var lastDir = 0; private var lastScrollT = -1L
  private fun map(v: Float) = ((v - cfg.regionMin) / (cfg.regionMax - cfg.regionMin)).coerceIn(0f, 1f)
  fun move(t: Long, x: Float, y: Float): List<Ev> {
    val (fx, fy) = filt.f(map(x), map(y), t)
    if (!shown || abs(fx - cx) > cfg.deadZone || abs(fy - cy) > cfg.deadZone) { cx = fx; cy = fy; shown = true }
    hist.addLast(Triple(t, cx, cy)); while (hist.isNotEmpty() && t - hist.first().first > 400) hist.removeFirst()
    return listOf(Ev.Pointer(cx, cy))
  }
  /** Where the cursor was before the fingers started closing. */
  fun positionBefore(t: Long): Pair<Float, Float> {
    val p = hist.lastOrNull { it.first <= t - cfg.clickRollbackMs } ?: hist.firstOrNull()
    return (p?.second ?: cx) to (p?.third ?: cy)
  }
  /** Keeps the cursor exactly on a point, for the whole time the fingers touch. */
  fun pin(x: Float, y: Float) { cx = x; cy = y; hist.clear(); filt.reset() }
  fun current(): Ev = Ev.Pointer(cx, cy)
  val visible get() = shown
  fun scroll(t: Long, py: Float): List<Ev> {
    if (anchorY < 0) { anchorY = py; return emptyList() }
    val dy = py - anchorY
    if (abs(dy) >= cfg.scrollStep) {
      val dir = if (dy > 0) 1 else -1
      val opp = lastDir != 0 && dir != lastDir && t - lastScrollT < cfg.scrollOppMs
      anchorY = py
      if (!opp) { lastDir = dir; lastScrollT = t; return listOf(Ev.Scroll(dy)) }
    }
    return emptyList()
  }
  fun release() { shown = false; filt.reset(); hist.clear(); anchorY = -1f }
  fun reset() { release(); cx = 0.5f; cy = 0.5f }
}
