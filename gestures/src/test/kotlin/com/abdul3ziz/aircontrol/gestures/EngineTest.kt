package com.abdul3ziz.aircontrol.gestures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EngineTest {
  private fun hand(cx: Float, cy: Float, s: Float = 0.2f, pose: String = "three"): HandFrame {
    val lm = Array(21) { Lm(cx, cy) }
    lm[0] = Lm(cx, cy + s); lm[9] = Lm(cx, cy)
    lm[5] = Lm(cx - 0.15f * s, cy); lm[13] = Lm(cx + 0.15f * s, cy); lm[17] = Lm(cx + 0.3f * s, cy)
    lm[1] = Lm(cx - 0.3f * s, cy + 0.8f * s); lm[2] = Lm(cx - 0.4f * s, cy + 0.6f * s)
    val ext = when (pose) {
      "palm" -> booleanArrayOf(true, true, true, true)
      "index", "pinch" -> booleanArrayOf(true, false, false, false)
      "two" -> booleanArrayOf(true, true, false, false)
      "three" -> booleanArrayOf(true, true, true, false)
      else -> booleanArrayOf(false, false, false, false)
    }
    val mcps = intArrayOf(5, 9, 13, 17); val pips = intArrayOf(6, 10, 14, 18); val tips = intArrayOf(8, 12, 16, 20)
    for (i in 0..3) {
      val x = lm[mcps[i]].x
      if (ext[i]) { lm[pips[i]] = Lm(x, cy - 0.45f * s); lm[tips[i]] = Lm(x, cy - 0.95f * s) }
      else { lm[pips[i]] = Lm(x, cy - 0.1f * s); lm[tips[i]] = Lm(x, cy + 0.35f * s) }
      lm[mcps[i] + 1] = Lm(x, cy - 0.05f * s)
    }
    when (pose) {
      "up" -> { lm[3] = Lm(cx, cy - 0.3f * s); lm[4] = Lm(cx, cy - 1.1f * s) }
      "down" -> { lm[3] = Lm(cx, cy + 1.4f * s); lm[4] = Lm(cx, cy + 2.2f * s) }
      "palm" -> { lm[3] = Lm(cx - 0.5f * s, cy + 0.5f * s); lm[4] = Lm(cx - 0.7f * s, cy + 0.3f * s) }
      else -> { lm[3] = Lm(cx - 0.3f * s, cy + 0.5f * s); lm[4] = Lm(cx - 0.05f * s, cy + 0.55f * s) }
    }
    if (pose == "pinch") { lm[8] = Lm(cx + 0.1f * s, cy - 0.05f * s); lm[4] = Lm(cx + 0.13f * s, cy - 0.02f * s); lm[6] = Lm(cx + 0.15f * s, cy + 0.3f * s) }
    return HandFrame(lm.toList(), true, 0)
  }
  private fun feed(e: GestureEngine, pose: String, x: Float, y: Float, t0: Long, ms: Long, step: Long = 40): List<Ev> {
    val out = mutableListOf<Ev>(); var t = t0
    while (t <= t0 + ms) { out.addAll(e.update(t, hand(x, y, pose = pose))); t += step }
    return out
  }
  @Test fun palmFiresOnce() {
    val e = GestureEngine(); val ev = feed(e, "palm", 0.5f, 0.5f, 0, 2000)
    assertEquals(1, ev.count { it is Ev.Hold && it.p == Pose.PALM })
  }
  @Test fun fistAfterPalm() {
    val e = GestureEngine(); feed(e, "palm", 0.5f, 0.5f, 0, 800)
    val ev = feed(e, "fist", 0.5f, 0.5f, 1200, 1200)
    assertEquals(1, ev.count { it is Ev.Hold && it.p == Pose.FIST })
  }
  @Test fun thumbUpFires() {
    val e = GestureEngine(); val ev = feed(e, "up", 0.5f, 0.5f, 0, 1000)
    assertEquals(1, ev.count { it is Ev.Hold && it.p == Pose.THUMB_UP })
  }
  @Test fun thumbDownFires() {
    val e = GestureEngine(); val ev = feed(e, "down", 0.5f, 0.5f, 0, 1000)
    assertEquals(1, ev.count { it is Ev.Hold && it.p == Pose.THUMB_DOWN })
  }
  private fun swipe(e: GestureEngine, x0: Float, x1: Float, y0: Float, y1: Float, t0: Long, ms: Long = 300): List<Ev> {
    val out = mutableListOf<Ev>(); val n = 8
    for (i in 0..n) {
      val f = i.toFloat() / n
      out.addAll(e.update(t0 + (ms * f).toLong(), hand(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f)))
    }
    return out
  }
  @Test fun swipeRight() { assertTrue(swipe(GestureEngine(), 0.2f, 0.55f, 0.5f, 0.5f, 0).any { it is Ev.Swipe && it.d == Dir.RIGHT }) }
  @Test fun swipeLeft() { assertTrue(swipe(GestureEngine(), 0.7f, 0.35f, 0.5f, 0.5f, 0).any { it is Ev.Swipe && it.d == Dir.LEFT }) }
  @Test fun swipeUp() { assertTrue(swipe(GestureEngine(), 0.5f, 0.5f, 0.7f, 0.35f, 0).any { it is Ev.Swipe && it.d == Dir.UP }) }
  @Test fun swipeDown() { assertTrue(swipe(GestureEngine(), 0.5f, 0.5f, 0.3f, 0.65f, 0).any { it is Ev.Swipe && it.d == Dir.DOWN }) }
  @Test fun returnSwipeSuppressed() {
    val e = GestureEngine(); swipe(e, 0.2f, 0.55f, 0.5f, 0.5f, 0)
    assertFalse(swipe(e, 0.55f, 0.2f, 0.5f, 0.5f, 400).any { it is Ev.Swipe })
  }
  @Test fun oppositeAfterWindow() {
    val e = GestureEngine(); swipe(e, 0.2f, 0.55f, 0.5f, 0.5f, 0)
    assertTrue(swipe(e, 0.55f, 0.2f, 0.5f, 0.5f, 1500).any { it is Ev.Swipe && it.d == Dir.LEFT })
  }
  @Test fun cooldownBlocksSecond() {
    val e = GestureEngine(); swipe(e, 0.2f, 0.55f, 0.5f, 0.5f, 0)
    assertFalse(swipe(e, 0.2f, 0.55f, 0.5f, 0.5f, 350).any { it is Ev.Swipe })
  }
  @Test fun slowDriftNoSwipe() { assertFalse(swipe(GestureEngine(), 0.3f, 0.4f, 0.5f, 0.5f, 0, 1500).any { it is Ev.Swipe }) }
  @Test fun jitterNoSwipe() {
    val e = GestureEngine(); val out = mutableListOf<Ev>()
    for (i in 0..40) out.addAll(e.update(i * 40L, hand(0.5f + (i % 2) * 0.01f, 0.5f)))
    assertFalse(out.any { it is Ev.Swipe })
  }
  @Test fun lostTolerance() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.5f))
    assertFalse(e.update(100, null).any { it is Ev.Lost })
    assertTrue(e.update(250, null).any { it is Ev.Lost })
    assertFalse(e.update(400, null).any { it is Ev.Lost })
  }
  @Test fun idleFps() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.5f)); e.update(1500, null)
    assertEquals(e.cfg.idleFps, e.fpsNow)
    e.update(1600, hand(0.5f, 0.5f)); assertEquals(e.cfg.activeFps, e.fpsNow)
  }
  @Test fun tinyHandIgnored() { assertTrue(GestureEngine().update(0, hand(0.5f, 0.5f, s = 0.02f, pose = "palm")).isEmpty()) }
  @Test fun pointerMoves() {
    val ev = feed(GestureEngine(), "index", 0.5f, 0.5f, 0, 200)
    val p = ev.filterIsInstance<Ev.Pointer>().last()
    assertTrue(p.x in 0f..1f && p.y in 0f..1f)
  }
  @Test fun deadZoneStopsJitter() {
    val e = GestureEngine(); feed(e, "index", 0.5f, 0.5f, 0, 300)
    val a = feed(e, "index", 0.5f, 0.5f, 340, 200).filterIsInstance<Ev.Pointer>().last()
    val b = feed(e, "index", 0.501f, 0.5f, 580, 200).filterIsInstance<Ev.Pointer>().last()
    assertTrue(abs(a.x - b.x) < 0.006f)
  }
  @Test fun pinchClicksOnce() {
    val e = GestureEngine(); feed(e, "index", 0.5f, 0.5f, 0, 300)
    assertEquals(1, feed(e, "pinch", 0.5f, 0.5f, 340, 500).count { it is Ev.Click })
  }
  @Test fun pinchAgainClicksAgain() {
    val e = GestureEngine(); feed(e, "index", 0.5f, 0.5f, 0, 300); feed(e, "pinch", 0.5f, 0.5f, 340, 300)
    feed(e, "index", 0.5f, 0.5f, 800, 200)
    assertEquals(1, feed(e, "pinch", 0.5f, 0.5f, 1100, 300).count { it is Ev.Click })
  }
  @Test fun fistDoesNotClick() { assertFalse(feed(GestureEngine(), "fist", 0.5f, 0.5f, 0, 600).any { it is Ev.Click }) }
  @Test fun twoFingerScroll() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.4f, pose = "two")); val out = mutableListOf<Ev>()
    for (i in 1..8) out.addAll(e.update(i * 40L, hand(0.5f, 0.4f + i * 0.02f, pose = "two")))
    assertTrue(out.any { it is Ev.Scroll && it.dy > 0 })
  }
  @Test fun scrollOppositeSuppressed() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.4f, pose = "two"))
    for (i in 1..8) e.update(i * 40L, hand(0.5f, 0.4f + i * 0.02f, pose = "two"))
    val out = mutableListOf<Ev>()
    for (i in 1..8) out.addAll(e.update(400 + i * 40L, hand(0.5f, 0.56f - i * 0.02f, pose = "two")))
    assertFalse(out.any { it is Ev.Scroll })
  }
  @Test fun oneEuroReducesJitter() {
    val f = OneEuro(); var sumIn = 0f; var sumOut = 0f; val mean = 0.5f
    for (i in 0..99) { val x = mean + if (i % 2 == 0) 0.02f else -0.02f; val y = f.filter(x, i * 40L); sumIn += abs(x - mean); sumOut += abs(y - mean) }
    assertTrue(sumOut < sumIn)
  }
  @Test fun regionMapping() {
    val e = GestureEngine()
    val ev = e.update(0, hand(e.cfg.regionMin, 0.5f, pose = "index")).filterIsInstance<Ev.Pointer>()
    assertTrue(ev.isNotEmpty() && ev.first().x < 0.1f)
  }
  @Test fun swipeRightAfterPalmHold() {
    val e = GestureEngine(); feed(e, "palm", 0.2f, 0.5f, 0, 600)
    val out = mutableListOf<Ev>()
    for (i in 1..8) out.addAll(e.update(600 + i * 40L, hand(0.2f + i * 0.045f, 0.5f, pose = "palm")))
    assertTrue(out.any { it is Ev.Swipe && it.d == Dir.RIGHT })
  }
  @Test fun swipeSurvivesOneMisreadFrame() {
    val e = GestureEngine(); val out = mutableListOf<Ev>()
    for (i in 0..8) out.addAll(e.update(i * 40L, hand(0.2f + i * 0.035f, 0.5f, pose = if (i == 3) "index" else "three")))
    assertTrue(out.any { it is Ev.Swipe && it.d == Dir.RIGHT })
  }
  private fun touching(finger: Int): HandFrame {
    val f = hand(0.5f, 0.5f, pose = "palm"); val lm = f.lm.toMutableList(); val tip = 8 + finger * 4
    lm[tip] = Lm(lm[tip].x, 0.45f); lm[4] = Lm(lm[tip].x + 0.01f, 0.455f)
    return f.copy(lm = lm)
  }
  @Test fun eachFingerTouchFiresOnce() {
    val poses = listOf(Pose.PINCH, Pose.PINCH_MIDDLE, Pose.PINCH_RING, Pose.PINCH_PINKY)
    for (i in 0..3) {
      val e = GestureEngine(GestureConfig(pointer = false)); val out = mutableListOf<Ev>()
      for (n in 0..30) out.addAll(e.update(n * 40L, touching(i)))
      assertEquals(listOf<Ev>(Ev.Touch(poses[i])), out)
    }
  }
  @Test fun openHandAfterTouchDoesNotPause() {
    val e = GestureEngine(GestureConfig(pointer = false))
    for (n in 0..10) e.update(n * 40L, touching(1))
    assertTrue(feed(e, "palm", 0.5f, 0.5f, 440, 1500).none { it is Ev.Hold })
  }
  @Test fun fistIsNotATouch() {
    val e = GestureEngine(GestureConfig(pointer = false))
    assertTrue(feed(e, "fist", 0.5f, 0.5f, 0, 1500).none { it is Ev.Touch })
  }
  @Test fun indexDoesNotMoveCursorWhenPointerOff() {
    val e = GestureEngine(GestureConfig(pointer = false))
    assertTrue(feed(e, "index", 0.5f, 0.5f, 0, 500).none { it is Ev.Pointer })
  }
  @Test fun mouthFiresOnceUntilClosed() {
    val m = MouthTrigger(); var n = 0
    for (i in 0..50) if (m.update(i * 100L, 0.8f)) n++
    assertEquals(1, n)
    m.update(5200, 0.1f)
    for (i in 53..60) if (m.update(i * 100L, 0.8f)) n++
    assertEquals(2, n)
  }
  @Test fun poseClassification() {
    assertEquals(Pose.PALM, HandMath.pose(hand(0.5f, 0.5f, pose = "palm"), 0.3f, 0.45f, false))
    assertEquals(Pose.FIST, HandMath.pose(hand(0.5f, 0.5f, pose = "fist"), 0.3f, 0.45f, false))
    assertEquals(Pose.INDEX, HandMath.pose(hand(0.5f, 0.5f, pose = "index"), 0.3f, 0.45f, false))
    assertEquals(Pose.TWO, HandMath.pose(hand(0.5f, 0.5f, pose = "two"), 0.3f, 0.45f, false))
    assertEquals(Pose.PINCH, HandMath.pose(hand(0.5f, 0.5f, pose = "pinch"), 0.3f, 0.45f, false))
    assertEquals(Pose.THUMB_UP, HandMath.pose(hand(0.5f, 0.5f, pose = "up"), 0.3f, 0.45f, false))
    assertEquals(Pose.THUMB_DOWN, HandMath.pose(hand(0.5f, 0.5f, pose = "down"), 0.3f, 0.45f, false))
  }
}
