package com.abdul3ziz.aircontrol.gestures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
  private fun hand(cx: Float, cy: Float, s: Float = 0.2f, pose: String = "open"): HandFrame {
    val lm = Array(21) { Lm(cx, cy) }
    lm[0] = Lm(cx, cy + s); lm[9] = Lm(cx, cy)
    lm[5] = Lm(cx - 0.15f * s, cy); lm[13] = Lm(cx + 0.15f * s, cy); lm[17] = Lm(cx + 0.3f * s, cy)
    lm[1] = Lm(cx - 0.3f * s, cy + 0.8f * s); lm[2] = Lm(cx - 0.4f * s, cy + 0.6f * s)
    val ext = when (pose) {
      "open" -> booleanArrayOf(true, true, true, true)
      "index", "click" -> booleanArrayOf(true, false, false, false)
      "two" -> booleanArrayOf(true, true, false, false)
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
      "open" -> { lm[3] = Lm(cx - 0.5f * s, cy + 0.5f * s); lm[4] = Lm(cx - 0.7f * s, cy + 0.3f * s) }
      "index" -> { lm[3] = Lm(cx - 0.5f * s, cy + 0.4f * s); lm[4] = Lm(cx - 0.7f * s, cy + 0.2f * s) }
      "click" -> { lm[6] = Lm(cx - 0.3f * s, cy - 0.45f * s); lm[8] = Lm(cx - 0.5f * s, cy - 0.3f * s); lm[3] = Lm(cx - 0.6f * s, cy + 0.1f * s); lm[4] = Lm(cx - 0.52f * s, cy - 0.27f * s) }
      else -> { lm[3] = Lm(cx - 0.3f * s, cy + 0.5f * s); lm[4] = Lm(cx - 0.05f * s, cy + 0.55f * s) }
    }
    return HandFrame(lm.toList(), false, 0)
  }

  /** Drives one engine with a scripted hand at 30 frames per second. */
  private class Rig(val e: GestureEngine = GestureEngine(GestureConfig(pointer = false))) {
    var t = 0L; var x = 0.5f; var y = 0.5f
    val out = mutableListOf<Ev>()
  }
  private fun Rig.hold(ms: Long, pose: String = "open", s: Float = 0.2f): Rig {
    val end = t + ms
    while (t < end) { out.addAll(e.update(t, hand(x, y, s, pose))); t += 33 }
    return this
  }
  private fun Rig.move(dx: Float, dy: Float, ms: Long = 200, pose: String = "open", s: Float = 0.2f): Rig {
    val n = (ms / 33).toInt(); val x0 = x; val y0 = y
    for (i in 1..n) { x = x0 + dx * i / n; y = y0 + dy * i / n; out.addAll(e.update(t, hand(x, y, s, pose))); t += 33 }
    return this
  }
  private fun Rig.swipes() = out.filterIsInstance<Ev.Swipe>().map { it.d }
  private fun cursorRig() = Rig(GestureEngine(GestureConfig(pointer = true)))

  @Test fun fourDirections() {
    for ((d, dir) in listOf((0f to -0.3f) to Dir.UP, (0f to 0.3f) to Dir.DOWN, (-0.3f to 0f) to Dir.LEFT, (0.3f to 0f) to Dir.RIGHT)) {
      assertEquals(listOf(dir), Rig().hold(300).move(d.first, d.second).hold(300).swipes())
    }
  }
  @Test fun farHandNeedsOnlyASmallMovement() {
    assertEquals(listOf(Dir.RIGHT), Rig().hold(300, s = 0.07f).move(0.09f, 0f, s = 0.07f).hold(300, s = 0.07f).swipes())
  }
  @Test fun nearHandNeedsALargerMovement() {
    assertTrue(Rig().hold(300, s = 0.35f).move(0.09f, 0f, s = 0.35f).hold(300, s = 0.35f).swipes().isEmpty())
    assertEquals(listOf(Dir.RIGHT), Rig().hold(300, s = 0.35f).move(0.32f, 0f, s = 0.35f).swipes())
  }
  @Test fun oneCommandForOneLongMovement() {
    val r = Rig(); r.x = 0.1f
    assertEquals(listOf(Dir.RIGHT), r.hold(300).move(0.8f, 0f, 700).hold(200).swipes())
  }
  @Test fun returnStrokeIsIgnored() {
    assertEquals(listOf(Dir.UP), Rig().hold(300).move(0f, -0.3f).hold(150).move(0f, 0.3f).hold(300).swipes())
  }
  @Test fun quickRepeatAfterRest() {
    val r = Rig(); r.x = 0.1f
    assertEquals(listOf(Dir.RIGHT, Dir.RIGHT), r.hold(300).move(0.3f, 0f).hold(350).move(0.3f, 0f).swipes())
  }
  @Test fun otherDirectionRightAway() {
    assertEquals(listOf(Dir.RIGHT, Dir.UP), Rig().hold(300).move(0.3f, 0f).hold(350).move(0f, -0.3f).swipes())
  }
  @Test fun raisingTheHandIntoViewIsNotASwipe() {
    val r = Rig(); r.y = 0.9f
    assertTrue(r.move(0f, -0.4f).hold(300).swipes().isEmpty())
  }
  @Test fun diagonalIsRefused() { assertTrue(Rig().hold(300).move(0.25f, -0.25f).hold(300).swipes().isEmpty()) }
  @Test fun jitterAndDriftDoNothing() {
    val r = Rig().hold(300)
    for (i in 0..30) { r.move(0.012f, 0f, 33).move(-0.012f, 0f, 33) }
    assertTrue(r.move(0.1f, 0f, 2000).swipes().isEmpty())
  }
  @Test fun aMisreadFrameDoesNotCancelASwipe() {
    val r = Rig().hold(300).move(0.1f, 0f, 66).move(0.05f, 0f, 33, "index").move(0.15f, 0f, 100)
    assertEquals(listOf(Dir.RIGHT), r.swipes())
  }
  @Test fun aFistDoesNotSwipe() { assertTrue(Rig().hold(300, "fist").move(0.3f, 0f, pose = "fist").swipes().isEmpty()) }
  @Test fun openHandHeldStillDoesNothing() { assertTrue(Rig().hold(3000).out.isEmpty()) }
  @Test fun fistAndThumbFireOnce() {
    assertEquals(listOf<Ev>(Ev.Hold(Pose.FIST)), Rig().hold(400).hold(2000, "fist").out)
    assertEquals(listOf<Ev>(Ev.Hold(Pose.THUMB_UP)), Rig().hold(2000, "up").out)
  }
  @Test fun extrasCanBeSwitchedOff() {
    val r = Rig(GestureEngine(GestureConfig(pointer = false, extras = false)))
    assertTrue(r.hold(1500, "fist").hold(1500, "up").out.isEmpty())
  }
  private fun touching(finger: Int): HandFrame {
    val f = hand(0.5f, 0.5f); val lm = f.lm.toMutableList(); val tip = 8 + finger * 4
    lm[tip] = Lm(lm[tip].x, 0.45f); lm[4] = Lm(lm[tip].x + 0.01f, 0.455f)
    return f.copy(lm = lm)
  }
  @Test fun eachFingerTouchFiresOnce() {
    val poses = listOf(Pose.PINCH, Pose.PINCH_MIDDLE, Pose.PINCH_RING, Pose.PINCH_PINKY)
    for (i in 0..3) {
      val e = GestureEngine(GestureConfig(pointer = false)); val out = mutableListOf<Ev>()
      for (n in 0..30) out.addAll(e.update(n * 33L, touching(i)))
      assertEquals(listOf<Ev>(Ev.Touch(poses[i])), out)
    }
  }
  @Test fun okSignStillWorksWithTheCursorOn() {
    val e = GestureEngine(GestureConfig(pointer = true)); val out = mutableListOf<Ev>()
    for (n in 0..30) out.addAll(e.update(n * 33L, touching(0)))
    assertEquals(listOf<Ev>(Ev.Touch(Pose.PINCH)), out)
  }
  @Test fun okSignAfterPointingIsAGestureNotAClick() {
    val r = cursorRig().hold(300, "index"); r.out.clear()
    for (n in 0..30) r.out.addAll(r.e.update(r.t + n * 33L, touching(0)))
    assertEquals(1, r.out.count { it == Ev.Touch(Pose.PINCH) })
    assertFalse(r.out.any { it is Ev.Click })
    assertEquals(1, r.out.count { it == Ev.PointerEnd })
  }
  @Test fun cursorFollowsTheIndex() {
    val r = cursorRig().hold(300, "index")
    val a = r.out.filterIsInstance<Ev.Pointer>().last()
    r.move(0.2f, 0f, 400, "index")
    assertTrue(r.out.filterIsInstance<Ev.Pointer>().last().x > a.x + 0.1f)
  }
  @Test fun changingGestureRemovesTheCursorAtOnce() {
    for (next in listOf("open", "fist", "two")) {
      val r = cursorRig().hold(300, "index"); r.out.clear(); r.hold(100, next)
      assertEquals(1, r.out.count { it == Ev.PointerEnd })
      r.out.clear(); r.hold(400, next)
      assertFalse(r.out.any { it is Ev.Pointer })
    }
  }
  @Test fun losingTheHandRemovesTheCursor() {
    val r = cursorRig().hold(300, "index")
    assertTrue(r.e.update(r.t + 300, null).contains(Ev.PointerEnd))
  }
  @Test fun oneClickPerTouch() {
    val r = cursorRig().hold(300, "index").hold(800, "click")
    assertEquals(1, r.out.count { it is Ev.Click })
    r.hold(300, "index").hold(300, "click")
    assertEquals(2, r.out.count { it is Ev.Click })
  }
  @Test fun clickKeepsTheCursorWhereItWas() {
    val r = cursorRig().hold(500, "index")
    val before = r.out.filterIsInstance<Ev.Pointer>().last()
    r.out.clear(); r.hold(300, "click")
    val click = r.out.filterIsInstance<Ev.Click>().single()
    assertEquals(before.x, click.x, 0.001f); assertEquals(before.y, click.y, 0.001f)
    assertTrue(r.out.filterIsInstance<Ev.Pointer>().all { it.x == click.x && it.y == click.y })
    assertFalse(r.out.contains(Ev.PointerEnd))
  }
  @Test fun noClickWithoutTheCursor() { assertFalse(cursorRig().hold(600).hold(600, "click").out.any { it is Ev.Click }) }
  @Test fun swipeOnlyModeStillSwipesAndNothingElse() {
    val r = Rig(GestureEngine(GestureConfig(pointer = false, extras = false)))
    r.hold(300).move(0.3f, 0f).hold(800, "fist").hold(800, "up").hold(500, "index")
    assertEquals(listOf<Ev>(Ev.Swipe(Dir.RIGHT)), r.out)
  }
  private fun travel(s: Float, dx: Float, dy: Float): Pair<Float, Float> {
    val r = cursorRig(); r.y = 0.6f
    r.hold(300, "index", s).move(dx * s, dy * s, 600, "index", s).hold(200, "index", s)
    val p = r.out.filterIsInstance<Ev.Pointer>().last()
    return p.x to p.y
  }
  @Test fun cursorReachesTheEdgesWithASmallMovementNearOrFar() {
    for (s in listOf(0.08f, 0.2f)) {
      assertTrue(travel(s, 0f, -1.3f).second < 0.05f)
      assertTrue(travel(s, 0f, 1.3f).second > 0.95f)
      assertTrue(travel(s, 1f, 0f).first > 0.95f)
    }
  }
  @Test fun aTremblingFingerKeepsTheCursorStill() {
    val r = cursorRig().hold(300, "index")
    for (i in 0..30) r.move(0.002f, 0f, 33, "index").move(-0.002f, 0f, 33, "index")
    val xs = r.out.filterIsInstance<Ev.Pointer>().map { it.x }
    assertTrue(xs.max() - xs.min() < 0.02f)
  }
  @Test fun theRightHandDoesNotSwipe() {
    val r = Rig(GestureEngine(GestureConfig(pointer = false, swipes = false)))
    assertTrue(r.hold(300).move(0.3f, 0f).hold(300).swipes().isEmpty())
  }
  @Test fun aSidewaysThumbDoesNothing() {
    val f = hand(0.5f, 0.5f, pose = "up"); val lm = f.lm.toMutableList()
    lm[3] = Lm(0.38f, 0.5f); lm[4] = Lm(0.28f, 0.49f)
    val e = GestureEngine(GestureConfig(pointer = false)); val out = mutableListOf<Ev>()
    for (n in 0..40) out.addAll(e.update(n * 33L, f.copy(lm = lm)))
    assertTrue(out.isEmpty())
  }
  @Test fun lostTolerance() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.5f))
    assertFalse(e.update(150, null).contains(Ev.Lost))
    assertTrue(e.update(300, null).contains(Ev.Lost))
  }
  @Test fun idleSlowsTheCamera() {
    val e = GestureEngine(); e.update(0, hand(0.5f, 0.5f)); e.update(4000, null)
    assertEquals(GestureConfig().idleFps, e.fpsNow)
  }
  @Test fun handsAreToldApart() {
    val l = HandGate(); assertTrue((0..10).all { l.isLeft(it * 33L, false, 0.97f) })
    val r = HandGate(); assertTrue((0..10).none { r.isLeft(it * 33L, true, 0.97f) })
  }
  @Test fun oneWrongFrameDoesNotFlipTheHand() {
    val g = HandGate(); (0..5).forEach { g.isLeft(it * 33L, false, 0.97f) }
    assertTrue(g.isLeft(200, true, 0.9f))
    val r = HandGate(); (0..5).forEach { r.isLeft(it * 33L, true, 0.97f) }
    assertFalse(r.isLeft(200, false, 0.9f))
  }
  @Test fun mouthFiresOnceUntilClosed() {
    val m = MouthTrigger(); var n = 0
    for (i in 0..50) if (m.update(i * 100L, 0.8f)) n++
    assertEquals(1, n)
    m.update(5200, 0.1f)
    for (i in 53..60) if (m.update(i * 100L, 0.8f)) n++
    assertEquals(2, n)
  }

  @Test fun veryDistantHandStillSwipes() {
    assertEquals(listOf(Dir.RIGHT), Rig().hold(300, s = 0.03f).move(0.05f, 0f, s = 0.03f).hold(300, s = 0.03f).swipes())
  }
  @Test fun veryDistantStillHandDoesNothing() {
    val r = Rig().hold(1500, s = 0.03f)
    assertTrue(r.swipes().isEmpty())
  }
  @Test fun nearHandUsesTheWholeFrame() {
    val t = RoiTracker(); t.found(0, 0.5f, 0.5f, 0.2f)
    assertEquals(Roi.FULL, t.next())
  }
  @Test fun distantHandIsMagnifiedAndTheWindowHoldsStill() {
    val t = RoiTracker(); t.found(0, 0.5f, 0.5f, 0.07f)
    val w = t.next()
    assertEquals(0.35f, w.s, 0.001f)
    t.found(30, 0.52f, 0.51f, 0.072f)
    assertEquals(w, t.next())
    t.found(60, 0.65f, 0.5f, 0.07f)
    assertTrue(t.next().left > w.left)
  }
  @Test fun searchStartsAgainOnlyAfterTheHandIsGoneForAWhile() {
    val t = RoiTracker(); repeat(RoiTracker.CONFIRM) { t.found(0, 0.5f, 0.5f, 0.07f) }
    val w = t.next()
    t.missed(100, w); assertEquals(w, t.next())
    t.missed(600, Roi.FULL); assertEquals(w, t.next())
    t.missed(600, w)
    repeat(RoiTracker.PATIENCE) { assertEquals(Roi.FULL, t.next()) }
    assertTrue((0..1).any { t.next().s < 1f })
  }
  @Test fun windowsStayInsideTheFrame() {
    val t = RoiTracker(); t.found(0, 0.02f, 0.99f, 0.02f)
    val w = t.next()
    assertTrue(w.left >= 0f && w.top >= 0f && w.left + w.s <= 1.0001f && w.top + w.s <= 1.0001f)
  }

  @Test fun swipingBackAfterAShortRestIsANewCommand() {
    assertEquals(listOf(Dir.UP, Dir.DOWN), Rig().hold(300).move(0f, -0.3f).hold(350).move(0f, 0.3f).hold(300).swipes())
  }
  @Test fun alternatingSwipesEachCountOnce() {
    val r = Rig().hold(300).move(0f, -0.3f).hold(350).move(0f, 0.3f).hold(350).move(0f, -0.3f).hold(300)
    assertEquals(listOf(Dir.UP, Dir.DOWN, Dir.UP), r.swipes())
  }
  @Test fun aFlickeringFistActsOnce() {
    val r = Rig().hold(400).hold(800, "fist").hold(100).hold(800, "fist")
    assertEquals(1, r.out.filterIsInstance<Ev.Hold>().size)
  }
  @Test fun aFistMadeAgainActsAgain() {
    val r = Rig().hold(400).hold(800, "fist").hold(600).hold(800, "fist")
    assertEquals(2, r.out.filterIsInstance<Ev.Hold>().size)
  }

  private fun Rig.fists() = out.count { it is Ev.Hold && it.p == Pose.FIST }
  @Test fun aFistThatWasNeverOpenDoesNothing() {
    for (size in floatArrayOf(0.05f, 0.2f, 0.4f)) assertEquals(0, Rig().hold(5000, "fist", size).fists())
  }
  @Test fun closingTheHandActsAtAnyDistance() {
    for (size in floatArrayOf(0.05f, 0.2f, 0.4f)) assertEquals(1, Rig().hold(500, s = size).hold(1500, "fist", size).fists())
  }
  @Test fun aFistAfterTheHandLeftDoesNothing() {
    val r = Rig().hold(500)
    repeat(20) { r.out.addAll(r.e.update(r.t, null)); r.t += 33 }
    assertEquals(0, r.hold(3000, "fist").fists())
  }
  @Test fun aFistSomewhereElseDoesNothing() {
    val r = Rig().hold(500); r.x = 0.95f; r.y = 0.05f
    assertEquals(0, r.hold(3000, "fist").fists())
  }
  @Test fun flickeringAfterTheScreenshotTakesNoSecondOne() {
    val r = Rig().hold(500).hold(900, "fist")
    repeat(10) { r.hold(200, "other").hold(500, "fist") }
    assertEquals(1, r.fists())
  }
  @Test fun aMagnifiedSightingMustRepeatBeforeItCounts() {
    val t = RoiTracker(); val zoom = Roi.around(0.5f, 0.5f, 0.45f)
    assertFalse(t.found(0, 0.5f, 0.5f, 0.05f, zoom))
    assertFalse(t.found(30, 0.5f, 0.5f, 0.05f, t.next()))
    t.found(60, 0.5f, 0.5f, 0.05f, t.next())
    assertTrue(t.found(90, 0.5f, 0.5f, 0.05f, t.next()))
  }
  @Test fun aNearHandCountsAtOnce() {
    assertTrue(RoiTracker().found(0, 0.5f, 0.5f, 0.2f))
  }
}
