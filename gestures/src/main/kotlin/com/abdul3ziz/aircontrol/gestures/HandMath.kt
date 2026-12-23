package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs
import kotlin.math.hypot

object HandMath {
  fun dist(a: Lm, b: Lm) = hypot(a.x - b.x, a.y - b.y)
  fun size(f: HandFrame) = dist(f.lm[0], f.lm[9]).coerceAtLeast(1e-4f)
  fun palm(f: HandFrame): Pair<Float, Float> {
    var x = 0f; var y = 0f
    for (i in intArrayOf(0, 5, 9, 13, 17)) { x += f.lm[i].x; y += f.lm[i].y }
    return x / 5f to y / 5f
  }
  private fun ext(f: HandFrame, tip: Int, pip: Int) = dist(f.lm[tip], f.lm[0]) > dist(f.lm[pip], f.lm[0]) * 1.12f
  fun fingers(f: HandFrame) = booleanArrayOf(ext(f, 8, 6), ext(f, 12, 10), ext(f, 16, 14), ext(f, 20, 18))
  fun thumbExt(f: HandFrame) = dist(f.lm[4], f.lm[17]) > dist(f.lm[3], f.lm[17]) * 1.05f
  fun pinchDist(f: HandFrame) = dist(f.lm[4], f.lm[8]) / size(f)
  private val TOUCH = arrayOf(Pose.PINCH, Pose.PINCH_MIDDLE, Pose.PINCH_RING, Pose.PINCH_PINKY)
  private val TIPS = intArrayOf(8, 12, 16, 20)
  /** The finger the thumb is touching, or null. A fist is rejected by asking for two other open fingers. */
  fun touch(f: HandFrame, close: Float, open: Float, wasPinched: Boolean, was: Pose?, strictIndex: Boolean): Pose? {
    val e = fingers(f); var best: Pose? = null; var bestD = Float.MAX_VALUE
    for (i in 0..3) {
      val d = dist(f.lm[4], f.lm[TIPS[i]]) / size(f)
      val held = was == TOUCH[i] || (i == 0 && wasPinched && (was == null || was !in TOUCH))
      if (d >= (if (held) open else close) || d >= bestD) continue
      if (dist(f.lm[TIPS[i]], f.lm[0]) / size(f) < (if (i == 0) 0.9f else 0.75f)) continue
      if ((i != 0 || strictIndex) && (0..3).count { it != i && e[it] } < 2) continue
      best = TOUCH[i]; bestD = d
    }
    return best
  }
  fun pose(f: HandFrame, close: Float, open: Float, wasPinched: Boolean, was: Pose? = null, strictIndex: Boolean = false): Pose {
    val e = fingers(f); val n = e.count { it }
    touch(f, close, open, wasPinched, was, strictIndex)?.let { return it }
    if (e[0] && e[1] && !e[2] && !e[3]) return Pose.TWO
    if (e[0] && !e[1] && !e[2] && !e[3]) return Pose.INDEX
    if (n == 4 && thumbExt(f)) return Pose.PALM
    if (n == 0 && thumbExt(f)) {
      val dy = f.lm[0].y - f.lm[4].y
      if (abs(dy) > size(f) * 0.9f) return if (dy > 0) Pose.THUMB_UP else Pose.THUMB_DOWN
    }
    if (n == 0 && !thumbExt(f)) return Pose.FIST
    return Pose.OTHER
  }
}
