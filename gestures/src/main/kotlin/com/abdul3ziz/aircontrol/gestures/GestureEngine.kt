package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs
import kotlin.math.hypot

/**
 * One state machine for all hand gestures. Exactly one mode is active at a time, changing mode cancels
 * whatever the previous one was doing, and a swipe needs the hand to come to rest before the next one.
 */
class GestureEngine(val cfg: GestureConfig = GestureConfig()) {
  private class Sample(val t: Long, val x: Float, val y: Float)
  private val hist = ArrayDeque<Sample>()
  private var lastSeen = -1L; private var lastHandT = -1L
  private var mode: Pose? = null; private var modeSince = 0L
  private var candidate: Pose? = null; private var candSince = 0L; private var candCount = 0
  private var size = 0f
  /** 1 for a near hand, smaller for a distant one: shrinks the thresholds that are in frame units. */
  private val far get() = (size / 0.1f).coerceIn(0.4f, 1f)
  private var ready = false; private var restSince = -1L
  private var lastSwipe: Dir? = null; private var lastSwipeT = Long.MIN_VALUE / 2
  private var lastCommand = Long.MIN_VALUE / 2
  private var stillSince = -1L; private var restedSinceSwipe = false
  /** When and where an open hand was last clearly seen; a fist has to come out of it. */
  private var armT = Long.MIN_VALUE / 2; private var armX = 0f; private var armY = 0f; private var armSize = 0f
  private var spent: Pose? = null; private var spentT = Long.MIN_VALUE / 2
  private var fired = false
  private var pinching = false; private var contactCount = 0; private var openCount = 0; private var releasedAt = Long.MIN_VALUE / 2
  private val ptr = PointerEngine(cfg)
  var lastPose: Pose? = null; private set
  var fpsNow = cfg.activeFps; private set
  var holdProgress = 0f; private set

  fun update(t: Long, f: HandFrame?): List<Ev> {
    val out = mutableListOf<Ev>()
    if (f == null || HandMath.size(f) !in cfg.handMin..cfg.handMax) {
      if (lastSeen >= 0 && t - lastSeen > cfg.lostToleranceMs) { if (ptr.visible) out.add(Ev.PointerEnd); softReset(); out.add(Ev.Lost) }
      fpsNow = if (lastHandT >= 0 && t - lastHandT >= cfg.idleAfterMs) cfg.idleFps else cfg.activeFps
      return out
    }
    fpsNow = cfg.activeFps; lastSeen = t; lastHandT = t
    val now = HandMath.size(f)
    size = if (size == 0f) now else size + (now - size) * 0.3f
    val (px, py) = HandMath.palm(f)
    track(Sample(t, px * f.aspect, py))

    val contact = touching(f)
    val raw = classify(f, contact)
    if (raw == mode) { candidate = null; candCount = 0 }
    else {
      if (raw != candidate) { candidate = raw; candSince = t; candCount = 0 }
      candCount++
      // Motion blur makes an open hand unreadable for a moment: do not drop a swipe for that.
      val enough = when {
        mode == null -> true
        mode == Pose.OPEN && raw == Pose.OTHER -> t - candSince >= 200
        mode == Pose.OPEN -> candCount >= 3
        mode == Pose.INDEX && raw == Pose.OTHER -> t - candSince >= 150
        // A very small hand is read less surely: ask for one more frame before changing.
        else -> candCount >= if (size < 0.06f) 3 else 2
      }
      if (enough) switchMode(raw, t, out)
    }
    val m = mode ?: return out
    if (m == Pose.OPEN && raw == Pose.OPEN && t - modeSince >= 130) { armT = t; armX = px * f.aspect; armY = py; armSize = size }
    lastPose = m
    val settling = candidate != null
    val speed = speed(t)
    val still = speed < maxOf(0.25f * far, 1.4f * size)
    if (m == Pose.OPEN && speed < maxOf(0.14f * far, 0.8f * size)) {
      if (stillSince < 0) stillSince = t
      if (t - stillSince >= cfg.reverseRestMs) restedSinceSwipe = true
    } else stillSince = -1

    when (m) {
      Pose.INDEX -> if (cfg.pointer) cursor(t, f, contact, settling, out)
      Pose.TWO -> if (!settling) out.addAll(ptr.scroll(t, py, cfg.scrollStep * far))
      Pose.PINCH, Pose.PINCH_MIDDLE, Pose.PINCH_RING, Pose.PINCH_PINKY ->
        if (!settling && !fired && still && t - modeSince >= cfg.touchMs && t - lastCommand >= cfg.cooldownMs) {
          out.add(Ev.Touch(m)); fired = true; lastCommand = t
        }
      Pose.FIST, Pose.THUMB_UP, Pose.THUMB_DOWN -> if (!fired) {
        val wait = if (m == Pose.FIST) cfg.holdMs else cfg.thumbMs
        holdProgress = ((t - modeSince).toFloat() / wait).coerceIn(0f, 1f)
        // The default command is a screenshot, and faces or objects can be taken for a closed hand.
        // Only the closing of a hand that was just seen open, in about the same place, counts.
        val trusted = m != Pose.FIST || (modeSince - armT <= cfg.armMs && size / armSize in 0.55f..1.8f &&
          hypot(px * f.aspect - armX, py - armY) <= 2.5f * armSize)
        if (!trusted) holdProgress = 0f
        else if (!settling && still && t - modeSince >= wait && t - lastCommand >= cfg.cooldownMs) {
          out.add(Ev.Hold(m)); fired = true; lastCommand = t; holdProgress = 0f
          if (m == Pose.FIST) armT = Long.MIN_VALUE / 2
        }
      }
      Pose.OPEN -> if (cfg.swipes) swipe(t, speed, out)
      Pose.OTHER -> {}
    }
    return out
  }

  private fun track(s: Sample) {
    val last = hist.lastOrNull()
    // A jump no real hand can make means tracking was re-acquired somewhere else.
    if (last != null && hypot(s.x - last.x, s.y - last.y) > maxOf(0.3f, 2.5f * size)) { hist.clear(); ready = false }
    hist.addLast(s)
    while (hist.isNotEmpty() && s.t - hist.first().t > 500) hist.removeFirst()
  }

  /** Speed over the last ~100 ms, which cancels landmark jitter. */
  private fun speed(t: Long): Float {
    val last = hist.lastOrNull() ?: return 0f
    val first = hist.lastOrNull { t - it.t >= 100 } ?: hist.firstOrNull() ?: return 0f
    val dt = (last.t - first.t) / 1000f
    return if (dt <= 0f) 0f else hypot(last.x - first.x, last.y - first.y) / dt
  }

  /** Thumb tip on index tip, with hysteresis. A closing fist is not a click. */
  private fun touching(f: HandFrame): Boolean {
    if (!cfg.pointer || mode != Pose.INDEX) return false
    if (!pinching && HandMath.othersOpen(f)) return false
    val d = HandMath.pinchDist(f)
    if (d >= (if (pinching) cfg.clickOpen else cfg.clickClose)) return false
    return pinching || HandMath.indexReaches(f)
  }

  private fun classify(f: HandFrame, contact: Boolean): Pose {
    // While clicking, the bent index must not be read as another gesture.
    if (cfg.pointer && mode == Pose.INDEX && (contact || pinching ||
        (HandMath.pinchDist(f) < 0.8f && HandMath.indexReaches(f) && !HandMath.othersOpen(f)))) return Pose.INDEX
    // A lifted little finger or a relaxed thumb must not make the cursor stutter.
    if (cfg.pointer && mode == Pose.INDEX && HandMath.stillPointing(f)) return Pose.INDEX
    val p = HandMath.pose(f, cfg.pinchClose, cfg.pinchOpen, mode == Pose.PINCH, mode, true)
    return when {
      p == Pose.OPEN -> p
      p == Pose.INDEX -> if (cfg.pointer) p else Pose.OTHER
      cfg.extras -> p
      else -> Pose.OTHER
    }
  }

  private fun switchMode(to: Pose, t: Long, out: MutableList<Ev>) {
    if (ptr.visible) out.add(Ev.PointerEnd)
    ptr.release()
    pinching = false; contactCount = 0; openCount = 0
    if (fired) { spent = mode; spentT = candSince }
    // A held or touching gesture that only flickered away has already done its job.
    fired = to == spent && candSince - spentT < cfg.refireMs
    holdProgress = 0f
    ready = false; restSince = -1; stillSince = -1
    mode = to; modeSince = candSince
    candidate = null; candCount = 0
  }

  private fun cursor(t: Long, f: HandFrame, contact: Boolean, settling: Boolean, out: MutableList<Ev>) {
    if (pinching) {
      openCount = if (contact) 0 else openCount + 1
      if (openCount >= 2) { pinching = false; releasedAt = t }
      out.add(ptr.current())
      return
    }
    if (contact && ptr.visible) {
      contactCount++
      // A clear touch clicks at once; a borderline one needs a second frame.
      if (contactCount >= 2 || HandMath.pinchDist(f) < cfg.clickClose * 0.8f) {
        val (x, y) = ptr.positionBefore(t)
        ptr.pin(x, y); pinching = true; contactCount = 0; openCount = 0
        out.add(ptr.current()); out.add(Ev.Click(x, y))
      } else out.add(ptr.current())
      return
    }
    contactCount = 0
    if (ptr.visible && (settling || t - releasedAt < 120)) out.add(ptr.current())
    else if (!settling) {
      // Tip and last joint together are much steadier than the tip alone.
      val x = (f.lm[8].x + f.lm[7].x) / 2 * f.aspect
      val y = (f.lm[8].y + f.lm[7].y) / 2
      // As the thumb closes in, slow down so the click lands where it was aimed.
      val precision = ((HandMath.pinchDist(f) - cfg.clickClose) / (0.5f - cfg.clickClose)).coerceIn(0.6f, 1f)
      out.addAll(ptr.move(t, x, y, size, if (f.captured >= 0) f.captured else t, precision))
    }
  }

  private fun swipe(t: Long, speed: Float, out: MutableList<Ev>) {
    val cur = hist.lastOrNull() ?: return
    if (!ready) {
      // Ready position: the hand has to be (nearly) still before a movement counts.
      if (speed < maxOf(0.14f * far, 0.8f * size)) {
        if (restSince < 0) restSince = t
        if (t - restSince >= cfg.restMs && t - lastCommand >= cfg.cooldownMs) { ready = true; hist.clear(); hist.addLast(cur) }
      } else restSince = -1
      return
    }
    val need = (cfg.swipeSize * size).coerceIn(cfg.swipeMin * far, cfg.swipeMax)
    for (i in 0 until hist.size - 1) {
      val s = hist[i]
      val dt = (t - s.t) / 1000f
      if (t - s.t > cfg.swipeMaxMs || dt <= 0f) continue
      val dx = cur.x - s.x; val dy = cur.y - s.y
      val ax = abs(dx); val ay = abs(dy)
      val major = maxOf(ax, ay)
      if (major < need || major / dt < maxOf(0.22f * far, need * 1.8f)) continue
      var path = 0f
      for (j in i until hist.size - 1) path += hypot(hist[j + 1].x - hist[j].x, hist[j + 1].y - hist[j].y)
      if (hypot(dx, dy) < path * cfg.straight) continue
      if (major < minOf(ax, ay) * cfg.axisDom) {
        // Clearly diagonal: refuse to guess a direction.
        if (hypot(dx, dy) >= need * 1.8f) { ready = false; restSince = -1 }
        continue
      }
      val d = if (ax > ay) { if (dx > 0) Dir.RIGHT else Dir.LEFT } else { if (dy > 0) Dir.DOWN else Dir.UP }
      ready = false; restSince = -1
      // The hand coming back is not a command.
      if (lastSwipe == opposite(d) && !restedSinceSwipe && t - lastSwipeT < cfg.oppSuppressMs) return
      lastSwipe = d; lastSwipeT = t; lastCommand = t; restedSinceSwipe = false; stillSince = -1
      out.add(Ev.Swipe(d))
      return
    }
  }

  private fun opposite(d: Dir) = when (d) { Dir.UP -> Dir.DOWN; Dir.DOWN -> Dir.UP; Dir.LEFT -> Dir.RIGHT; Dir.RIGHT -> Dir.LEFT }

  private fun softReset() {
    hist.clear(); ptr.release()
    mode = null; candidate = null; candCount = 0; size = 0f
    armT = Long.MIN_VALUE / 2
    ready = false; restSince = -1; fired = false; holdProgress = 0f
    pinching = false; contactCount = 0; openCount = 0
    lastSeen = -1; lastPose = null
  }
}
