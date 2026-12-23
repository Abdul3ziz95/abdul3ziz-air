package com.abdul3ziz.aircontrol.gestures

/** Fires once when the mouth stays open, and re-arms only after it closes. */
class MouthTrigger(private val openAt: Float = 0.5f, private val closeAt: Float = 0.25f, private val holdMs: Long = 350, private val cooldownMs: Long = 1200) {
  private var since = -1L
  private var latched = false
  private var last = Long.MIN_VALUE / 2
  fun update(t: Long, open: Float?): Boolean {
    if (open == null || open < closeAt) { since = -1L; latched = false; return false }
    if (open < openAt) { since = -1L; return false }
    if (since < 0) since = t
    if (latched || t - since < holdMs || t - last < cooldownMs) return false
    latched = true; last = t
    return true
  }
}
