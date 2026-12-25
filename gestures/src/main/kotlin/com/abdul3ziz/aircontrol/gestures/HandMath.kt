package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs
import kotlin.math.hypot

object HandMath {
  fun dist(a: Lm, b: Lm) = hypot(a.x - b.x, a.y - b.y)
  private fun flat(a: Lm, b: Lm, aspect: Float) = hypot((a.x - b.x) * aspect, a.y - b.y)
  /** Visible hand size. The knuckle width covers for a palm tilted toward the camera. */
  fun size(f: HandFrame) = maxOf(flat(f.lm[0], f.lm[9], f.aspect), 1.25f * flat(f.lm[5], f.lm[17], f.aspect)).coerceAtLeast(1e-4f)
  fun palm(f: HandFrame): Pair<Float, Float> {
    var x = 0f; var y = 0f
    for (i in intArrayOf(0, 5, 9, 13, 17)) { x += f.lm[i].x; y += f.lm[i].y }
    return x / 5f to y / 5f
  }
  private fun shape(f: HandFrame) = f.world ?: f.lm
  private fun d3(a: Lm, b: Lm): Float { val x = a.x - b.x; val y = a.y - b.y; val z = a.z - b.z; return kotlin.math.sqrt(x * x + y * y + z * z) }
  private fun shapeSize(f: HandFrame) = d3(shape(f)[0], shape(f)[9]).coerceAtLeast(1e-4f)
  private fun ext(f: HandFrame, tip: Int, pip: Int) = shape(f).let { d3(it[tip], it[0]) > d3(it[pip], it[0]) * 1.12f }
  fun fingers(f: HandFrame) = booleanArrayOf(ext(f, 8, 6), ext(f, 12, 10), ext(f, 16, 14), ext(f, 20, 18))
  fun thumbExt(f: HandFrame) = shape(f).let { d3(it[4], it[17]) > d3(it[3], it[17]) * 1.05f }
  fun pinchDist(f: HandFrame) = shape(f).let { d3(it[4], it[8]) / shapeSize(f) }
  fun indexReaches(f: HandFrame): Boolean {
    val p = shape(f); val n = shapeSize(f)
    // The index must still be out in front, and the thumb on it rather than on the middle finger.
    return d3(p[8], p[0]) / n >= 0.9f && d3(p[4], p[12]) > d3(p[4], p[8]) * 1.1f
  }
  /** At least two of the middle, ring and little fingers are out: an OK sign, not a pointing hand. */
  fun othersOpen(f: HandFrame) = fingers(f).drop(1).count { it } >= 2
  /** Index out with the middle and ring fingers folded. */
  fun stillPointing(f: HandFrame): Boolean {
    val e = fingers(f)
    return e[0] && !e[1] && !e[2] && pinchDist(f) >= 0.8f
  }
  /**
   * A thumbs-up or thumbs-down that cannot be mistaken: the thumb is straight, clear of the hand,
   * close to vertical and beyond every other finger joint. Anything less is ignored.
   */
  private fun thumbDir(f: HandFrame): Pose? {
    val p = shape(f); val n = shapeSize(f)
    if (d3(p[4], p[5]) / n < 0.7f) return null
    val a = p[2]; val b = p[3]; val c = p[4]
    val len = d3(a, b) * d3(b, c)
    if (len <= 0f || ((b.x - a.x) * (c.x - b.x) + (b.y - a.y) * (c.y - b.y) + (b.z - a.z) * (c.z - b.z)) / len < 0.75f) return null
    val dx = (f.lm[4].x - f.lm[2].x) * f.aspect; val dy = f.lm[4].y - f.lm[2].y
    if (abs(dy) < abs(dx) * 1.2f) return null
    val margin = 0.2f * size(f)
    return if (dy < 0) { if ((5..20).all { f.lm[4].y < f.lm[it].y - margin }) Pose.THUMB_UP else null }
    else { if ((5..20).all { f.lm[4].y > f.lm[it].y + margin }) Pose.THUMB_DOWN else null }
  }
  private val TOUCH = arrayOf(Pose.PINCH, Pose.PINCH_MIDDLE, Pose.PINCH_RING, Pose.PINCH_PINKY)
  private val TIPS = intArrayOf(8, 12, 16, 20)
  /** The finger the thumb is touching, or null. A fist is rejected by asking for two other open fingers. */
  fun touch(f: HandFrame, close: Float, open: Float, wasPinched: Boolean, was: Pose?, strictIndex: Boolean): Pose? {
    val e = fingers(f); val p = shape(f); val size = shapeSize(f)
    val d = FloatArray(4) { d3(p[4], p[TIPS[it]]) / size }
    var best = -1; var held = false
    for (i in 0..3) {
      val h = was == TOUCH[i] || (i == 0 && wasPinched && (was == null || was !in TOUCH))
      if (d[i] >= (if (h) open else close) || (best >= 0 && d[i] >= d[best])) continue
      if (d3(p[TIPS[i]], p[0]) / size < 0.75f) continue
      if ((i != 0 || strictIndex) && (0..3).count { it != i && e[it] } < 2) continue
      best = i; held = h
    }
    if (best < 0) return null
    // Two fingertips almost equally close to the thumb: do not guess which one was meant.
    if (!held && (0..3).any { it != best && d[it] < d[best] * 1.2f }) return null
    return TOUCH[best]
  }
  fun pose(f: HandFrame, close: Float, open: Float, wasPinched: Boolean, was: Pose? = null, strictIndex: Boolean = false): Pose {
    val e = fingers(f); val n = e.count { it }
    touch(f, close, open, wasPinched, was, strictIndex)?.let { return it }
    if (e[0] && e[1] && !e[2] && !e[3]) return Pose.TWO
    if (e[0] && !e[1] && !e[2] && !e[3]) return Pose.INDEX
    if (n >= 3) return Pose.OPEN
    if (n == 0) {
      thumbDir(f)?.let { return it }
      // A thumb held away from the hand but not clearly up or down means nothing.
      val p = shape(f)
      if (!thumbExt(f) || d3(p[4], p[5]) / shapeSize(f) < 0.7f) return Pose.FIST
    }
    return Pose.OTHER
  }
}
