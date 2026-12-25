package com.abdul3ziz.aircontrol.gestures

/** Tells which hand is in view. Handedness is smoothed so one wrong frame changes nothing. */
class HandGate(private val forgetMs: Long = 300) {
  private var belief = 0f
  private var left = false
  private var lastT = -1L

  /** [right] is the hand reported by the model for this frame, [score] its confidence. */
  fun isLeft(t: Long, right: Boolean, score: Float): Boolean {
    val fresh = lastT < 0 || t - lastT > forgetMs
    lastT = t
    val vote = (if (right) -1f else 1f) * ((score - 0.5f) * 2f).coerceIn(0.1f, 1f)
    belief = if (fresh) vote else belief * 0.7f + vote * 0.3f
    left = if (fresh) belief > 0f else belief > (if (left) -0.2f else 0.2f)
    return left
  }
}
