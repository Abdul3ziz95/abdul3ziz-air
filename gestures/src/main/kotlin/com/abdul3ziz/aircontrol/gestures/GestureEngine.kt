package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class GestureEngine(val cfg: GestureConfig = GestureConfig()) {
  private val traj = ArrayDeque<Triple<Long, Float, Float>>()
  private var lastSeen = -1L; private var lastHandT = -1L; private var lastHoldFire = Long.MIN_VALUE / 2; private var lastSwipeFire = Long.MIN_VALUE / 2
  private var stable: Pose? = null; private var candidate: Pose? = null
  private var lastSwipe: Dir? = null; private var lastSwipeT = -1L
  private var heldPose: Pose? = null; private var heldSince = 0L; private var latched = false
  private var pinched = false
  private var appearedAt = 0L
  private var touchPose: Pose? = null; private var touchSince = 0L; private var touched = false; private var lastTouch = Long.MIN_VALUE / 2
  private val ptr = PointerEngine(cfg)
  var lastPose: Pose? = null; private set
  var fpsNow = cfg.activeFps; private set
  var holdProgress = 0f; private set
  fun update(t: Long, f: HandFrame?): List<Ev> {
    val out = mutableListOf<Ev>()
    if (f == null || HandMath.size(f) !in cfg.handMin..cfg.handMax) {
      if (lastSeen >= 0 && t - lastSeen > cfg.lostToleranceMs) { softReset(); out.add(Ev.Lost) }
      fpsNow = if (lastHandT >= 0 && t - lastHandT >= cfg.idleAfterMs) cfg.idleFps else cfg.activeFps
      holdProgress = 0f
      return out
    }
    if (lastSeen < 0) appearedAt = t
    fpsNow = cfg.activeFps; lastSeen = t; lastHandT = t
    val raw = HandMath.pose(f, cfg.pinchClose, cfg.pinchOpen, pinched, stable, !cfg.pointer)
    // A single misread frame must not change mode: a new pose needs two frames in a row.
    if (stable == null || raw == stable || raw == candidate) stable = raw
    candidate = raw
    val pose = stable ?: raw
    lastPose = pose; pinched = pose == Pose.PINCH
    val (px, py) = HandMath.palm(f)
    traj.addLast(Triple(t, px, py))
    while (traj.isNotEmpty() && t - traj.first().first > cfg.swipeMaxMs) traj.removeFirst()
    val isTouch = pose == Pose.PINCH_MIDDLE || pose == Pose.PINCH_RING || pose == Pose.PINCH_PINKY || (pose == Pose.PINCH && !cfg.pointer)
    if (!isTouch) touchPose = null
    if (isTouch) {
      ptr.release(); traj.clear(); unlatch()
      if (touchPose != pose) { touchPose = pose; touchSince = t; touched = false }
      if (!touched && t - touchSince >= cfg.touchMs && t - lastTouch >= cfg.cooldownMs) { out.add(Ev.Touch(pose)); touched = true; lastTouch = t }
    } else when (pose) {
      Pose.INDEX -> { if (cfg.pointer) out.addAll(ptr.move(t, f.lm[8].x, f.lm[8].y)) else ptr.release(); traj.clear(); unlatch() }
      Pose.TWO -> { out.addAll(ptr.scroll(t, py)); traj.clear(); unlatch() }
      Pose.PINCH -> { out.addAll(ptr.pinch(t)); traj.clear(); unlatch() }
      else -> {
        ptr.release()
        if (pose == Pose.PALM && t - lastTouch < 2500) { heldPose = Pose.PALM; latched = true }
        val vel = velocity(t)
        if (pose == Pose.PALM || pose == Pose.FIST || pose == Pose.THUMB_UP || pose == Pose.THUMB_DOWN) {
          if (heldPose != pose) { heldPose = pose; heldSince = t; latched = false }
          val need = if (pose == Pose.PALM) cfg.palmHoldMs else cfg.holdMs
          holdProgress = ((t - heldSince).toFloat() / need).coerceIn(0f, 1f)
          if (!latched && t - heldSince >= need && vel <= cfg.holdMaxVel && t - lastHoldFire >= cfg.cooldownMs) {
            out.add(Ev.Hold(pose)); latched = true; lastHoldFire = t
          }
        } else { heldPose = null; latched = false; holdProgress = 0f }
        // Judge the hand only on frames that agree with the settled pose, so one misread frame keeps the swipe alive.
        if (raw == pose && pose != Pose.PALM && HandMath.fingers(f).count { it } < 3) traj.clear()
        if (t - appearedAt < cfg.warmupMs) traj.clear()
        if (traj.size >= 3) {
          val (t0, x0, y0) = traj.first()
          val dx = px - x0; val dy = py - y0; val dt = (t - t0) / 1000f
          if (dt > 0.05f) {
            val ax = abs(dx); val ay = abs(dy); var d: Dir? = null
            if (ax >= cfg.swipeMinDist && ax >= ay * cfg.axisDom && ax / dt >= cfg.swipeMinVel) d = if (dx > 0) Dir.RIGHT else Dir.LEFT
            else if (ay >= cfg.swipeMinDist && ay >= ax * cfg.axisDom && ay / dt >= cfg.swipeMinVel) d = if (dy > 0) Dir.DOWN else Dir.UP
            if (d != null && t - lastSwipeFire >= cfg.cooldownMs && !suppressed(d, t)) {
              out.add(Ev.Swipe(d)); lastSwipeFire = t; lastSwipe = d; lastSwipeT = t; traj.clear()
            }
          }
        }
      }
    }
    return out
  }
  private fun velocity(t: Long): Float {
    if (traj.size < 2) return 0f
    val (t0, x0, y0) = traj.first(); val (t1, x1, y1) = traj.last()
    val dt = (t1 - t0) / 1000f; if (dt <= 0f) return 0f
    return HandMath.dist(Lm(x0, y0), Lm(x1, y1)) / dt
  }
  private fun suppressed(d: Dir, t: Long): Boolean {
    val l = lastSwipe ?: return false
    if (t - lastSwipeT > cfg.oppSuppressMs) return false
    return (l == Dir.LEFT && d == Dir.RIGHT) || (l == Dir.RIGHT && d == Dir.LEFT) ||
      (l == Dir.UP && d == Dir.DOWN) || (l == Dir.DOWN && d == Dir.UP)
  }
  private fun unlatch() { heldPose = null; latched = false; holdProgress = 0f }
  private fun softReset() { traj.clear(); heldPose = null; latched = false; pinched = false; touchPose = null; stable = null; candidate = null; ptr.reset(); lastSeen = -1; lastPose = null }
}
