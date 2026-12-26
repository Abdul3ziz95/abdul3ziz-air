package com.abdul3ziz.aircontrol.gestures

/** A square part (in relative terms) of the upright, unmirrored camera frame. [s] is 1 for all of it. */
data class Roi(val left: Float, val top: Float, val s: Float) {
  companion object {
    val FULL = Roi(0f, 0f, 1f)
    fun around(x: Float, y: Float, s: Float) = Roi((x - s / 2).coerceIn(0f, 1f - s), (y - s / 2).coerceIn(0f, 1f - s), s)
  }
}

/**
 * Chooses what the hand model gets to see. The model shrinks its input, so a distant hand is only a
 * few pixels of the whole frame: it is searched for and then followed in a magnified part of it.
 * A near hand is always seen in the full frame.
 */
class RoiTracker(private val holdMs: Long = 450) {
  private var locked: Roi? = null
  private var seenAt = 0L
  private var step = 0
  private var hits = 0
  private var idle = 0

  /** The window for the next camera frame. */
  @Synchronized fun next(): Roi {
    locked?.let { return it }
    // Look at the whole picture first; magnify only when nothing has turned up for a while.
    if (idle < PATIENCE) { idle++; return Roi.FULL }
    val r = SEARCH[step]; step = (step + 1) % SEARCH.size
    return r
  }

  /**
   * A hand was found. [x] and [y] are its centre in the unmirrored full frame and [size] its size as a
   * fraction of the frame height.
   */
  @Synchronized fun found(t: Long, x: Float, y: Float, size: Float, used: Roi = Roi.FULL): Boolean {
    seenAt = t; idle = 0
    hits++
    // A near hand in the plain picture is believed at once; anything else several times over.
    val trusted = (used.s == 1f && size >= NEAR) || hits >= CONFIRM
    if (trusted) hits = maxOf(hits, CONFIRM)
    var want = (size / FILL).coerceIn(MIN, 1f)
    val cur = locked
    // Hysteresis: moving the window makes the model search again, so only do it when it is worth it.
    val fullFrom = if (cur?.s == 1f) 0.7f else 0.85f
    if (want > fullFrom) want = 1f
    if (cur != null) {
      val zoomFits = if (want == 1f) cur.s == 1f else want / cur.s in 0.65f..1.5f
      val m = cur.s * EDGE
      val inside = (cur.left <= 0f || x > cur.left + m) && (cur.left + cur.s >= 1f || x < cur.left + cur.s - m) &&
        (cur.top <= 0f || y > cur.top + m) && (cur.top + cur.s >= 1f || y < cur.top + cur.s - m)
      if (zoomFits && inside) return trusted
    }
    locked = if (want == 1f) Roi.FULL else Roi.around(x, y, want)
    return trusted
  }

  /** No hand in [used]. Results of frames taken before the window changed are ignored. */
  @Synchronized fun missed(t: Long, used: Roi) {
    val cur = locked ?: return
    if (used != cur) return
    // A sighting that never got confirmed is dropped at once.
    if (hits < CONFIRM || t - seenAt > holdMs) { locked = null; step = 0; hits = 0; idle = 0 }
  }

  companion object {
    /** Hand size relative to the window that the model reads well. */
    private const val FILL = 0.2f
    private const val MIN = 0.28f
    private const val NEAR = 0.07f
    const val CONFIRM = 4
    const val PATIENCE = 24
    private const val EDGE = 0.22f
    /** Every other frame looks at everything; the rest magnify the middle, then above and below it. */
    val SEARCH = listOf(
      Roi.FULL, Roi.around(0.5f, 0.5f, 0.55f),
      Roi.FULL, Roi.around(0.3f, 0.45f, 0.45f),
      Roi.FULL, Roi.around(0.7f, 0.45f, 0.45f),
      Roi.FULL, Roi.around(0.5f, 0.75f, 0.45f),
      Roi.FULL, Roi.around(0.5f, 0.25f, 0.45f))
  }
}
