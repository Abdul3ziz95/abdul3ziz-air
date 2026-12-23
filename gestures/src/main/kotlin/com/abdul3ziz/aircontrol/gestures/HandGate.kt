package com.abdul3ziz.aircontrol.gestures

/** Lets only the left hand through. Handedness is smoothed so one wrong frame changes nothing. */
class HandGate(private val forgetMs: Long = 300) {
  private var belief = 0f
  private var accepted = false
  private var lastT = -1L

  /** [right] is the hand reported by the model for this frame, [score] its confidence. */
  fun accept(t: Long, right: Boolean, score: Float): Boolean {
    val fresh = lastT < 0 || t - lastT > forgetMs
    lastT = t
    val vote = (if (right) -1f else 1f) * ((score - 0.5f) * 2f).coerceIn(0.1f, 1f)
    belief = if (fresh) vote else belief * 0.7f + vote * 0.3f
    if (fresh) accepted = false
    accepted = belief > (if (accepted) -0.2f else 0.35f)
    return accepted
  }
}
