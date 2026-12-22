package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class PointerEngine(private val cfg: GestureConfig) {
  private val filt = OneEuro2(cfg.cursorMc, cfg.cursorBeta)
  private var cx = 0.5f; private var cy = 0.5f; private var shown = false
  private val hist = ArrayDeque<Triple<Long, Float, Float>>()
  private var pinchStart = -1L; private var clicked = false
  private var anchorY = -1f; private var lastDir = 0; private var lastScrollT = -1L
  private fun map(v: Float) = ((v - cfg.regionMin) / (cfg.regionMax - cfg.regionMin)).coerceIn(0f, 1f)
  fun move(t: Long, x: Float, y: Float): List<Ev> {
    val (fx, fy) = filt.f(map(x), map(y), t)
    if (!shown || abs(fx - cx) > cfg.deadZone || abs(fy - cy) > cfg.deadZone) { cx = fx; cy = fy; shown = true }
    hist.addLast(Triple(t, cx, cy)); while (hist.isNotEmpty() && t - hist.first().first > 400) hist.removeFirst()
    pinchStart = -1; clicked = false
    return listOf(Ev.Pointer(cx, cy))
  }
  fun pinch(t: Long): List<Ev> {
    if (pinchStart < 0) { pinchStart = t; clicked = false }
    if (!clicked && t - pinchStart >= 40) {
      clicked = true
      val p = hist.firstOrNull { it.first >= t - cfg.clickRollbackMs } ?: hist.lastOrNull()
      return listOf(Ev.Click(p?.second ?: cx, p?.third ?: cy))
    }
    return emptyList()
  }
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
  fun release() { shown = false; filt.reset(); hist.clear(); pinchStart = -1; clicked = false; anchorY = -1f }
  fun reset() { release(); cx = 0.5f; cy = 0.5f }
}
