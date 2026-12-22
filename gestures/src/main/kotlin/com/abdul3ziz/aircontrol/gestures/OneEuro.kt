package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class OneEuro(private val minCutoff: Float = 1.2f, private val beta: Float = 6f, private val dCutoff: Float = 1f) {
  private var xf: Float? = null; private var dxf = 0f; private var lastT = -1L
  private fun alpha(cutoff: Float, dt: Float): Float {
    val tau = 1f / (2f * Math.PI.toFloat() * cutoff); return 1f / (1f + tau / dt)
  }
  fun filter(x: Float, tMs: Long): Float {
    val dt = if (lastT < 0) 1f / 30f else (tMs - lastT).coerceAtLeast(1L) / 1000f
    lastT = tMs
    val dx = if (xf == null) 0f else (x - xf!!) / dt
    val ad = alpha(dCutoff, dt); dxf = ad * dx + (1 - ad) * dxf
    val ax = alpha(minCutoff + beta * abs(dxf), dt)
    val v = if (xf == null) x else ax * x + (1 - ax) * xf!!
    xf = v; return v
  }
  fun reset() { xf = null; dxf = 0f; lastT = -1 }
}
class OneEuro2(mc: Float = 1.2f, b: Float = 6f) {
  private val fx = OneEuro(mc, b); private val fy = OneEuro(mc, b)
  fun f(x: Float, y: Float, t: Long): Pair<Float, Float> = fx.filter(x, t) to fy.filter(y, t)
  fun reset() { fx.reset(); fy.reset() }
}
