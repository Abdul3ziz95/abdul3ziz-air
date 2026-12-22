#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Abdul3ziz Air Control — project generator. Run: python3 bootstrap.py [target_dir]"""
import os, sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
FILES = {}

FILES["settings.gradle.kts"] = r'''pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Abdul3zizAirControl"
include(":app", ":gestures")
'''

FILES["build.gradle.kts"] = r'''plugins {
  id("com.android.application") version "8.10.1" apply false
  id("org.jetbrains.kotlin.android") version "2.1.21" apply false
  id("org.jetbrains.kotlin.jvm") version "2.1.21" apply false
  id("org.jetbrains.kotlin.plugin.compose") version "2.1.21" apply false
  id("org.jetbrains.kotlin.plugin.serialization") version "2.1.21" apply false
}
'''

FILES["gradle.properties"] = r'''org.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
org.gradle.parallel=true
org.gradle.caching=true
kotlin.code.style=official
'''

FILES[".gitignore"] = r'''*.iml
.gradle/
local.properties
.idea/
build/
captures/
.externalNativeBuild/
.cxx/
*.keystore
*.jks
app/src/main/assets/hand_landmarker.task
'''

FILES["gestures/build.gradle.kts"] = r'''plugins { id("org.jetbrains.kotlin.jvm") }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(17)) } }
dependencies { testImplementation("junit:junit:4.13.2") }
tasks.test { useJUnit(); testLogging { events("passed", "failed", "skipped") } }
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/Model.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

data class Lm(val x: Float, val y: Float, val z: Float = 0f)
data class HandFrame(val lm: List<Lm>, val right: Boolean, val t: Long)
enum class Dir { UP, DOWN, LEFT, RIGHT }
enum class Pose { PALM, FIST, THUMB_UP, THUMB_DOWN, INDEX, TWO, PINCH, OTHER }
sealed class Ev {
  data class Swipe(val d: Dir) : Ev()
  data class Hold(val p: Pose) : Ev()
  data class Pointer(val x: Float, val y: Float) : Ev()
  data class Click(val x: Float, val y: Float) : Ev()
  data class Scroll(val dy: Float) : Ev()
  object Lost : Ev()
}
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/OneEuro.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class OneEuro(private val minCutoff: Float = 1.2f, private val beta: Float = 6f, private val dCutoff: Float = 1f) {
  private var xf: Float? = null; private var dxf = 0f; private var lastT = -1L
  private fun alpha(cutoff: Float, dt: Float): Float {
    val tau = 1f / (2f * Math.PI.toFloat() * cutoff); return 1f / (1f + tau / dt)
  }
  fun filter(x: Float, tMs: Long): Float {
    val dt = if (lastT < 0) 1f / 30f else (tMs - lastT).coerceAtLeast(1L) / 1000f
    lastT = tMs
    val dx = if (xf == null) 0f else (x - xf!!) / dt
    val ad = alpha(dCutoff, dt); dxf = ad * dx + (1 - ad) * dxf
    val ax = alpha(minCutoff + beta * abs(dxf), dt)
    val v = if (xf == null) x else ax * x + (1 - ax) * xf!!
    xf = v; return v
  }
  fun reset() { xf = null; dxf = 0f; lastT = -1 }
}
class OneEuro2(mc: Float = 1.2f, b: Float = 6f) {
  private val fx = OneEuro(mc, b); private val fy = OneEuro(mc, b)
  fun f(x: Float, y: Float, t: Long): Pair<Float, Float> = fx.filter(x, t) to fy.filter(y, t)
  fun reset() { fx.reset(); fy.reset() }
}
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/HandMath.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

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
  fun pose(f: HandFrame, close: Float, open: Float, wasPinched: Boolean): Pose {
    val e = fingers(f); val n = e.count { it }
    val pd = pinchDist(f)
    val pinched = if (wasPinched) pd < open else pd < close
    val reach = dist(f.lm[8], f.lm[0]) / size(f)
    if (pinched && reach >= 0.9f) return Pose.PINCH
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
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/GestureConfig.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

data class GestureConfig(
  val swipeMinDist: Float = 0.22f, val swipeMinVel: Float = 0.8f, val swipeMaxMs: Long = 600,
  val axisDom: Float = 1.5f, val oppSuppressMs: Long = 900,
  val holdMs: Long = 500, val holdMaxVel: Float = 0.30f,
  val cooldownMs: Long = 700, val lostToleranceMs: Long = 150,
  val pinchClose: Float = 0.30f, val pinchOpen: Float = 0.45f,
  val idleAfterMs: Long = 1000, val activeFps: Int = 24, val idleFps: Int = 8,
  val handMin: Float = 0.06f, val handMax: Float = 0.60f,
  val scrollStep: Float = 0.07f, val scrollOppMs: Long = 500,
  val deadZone: Float = 0.006f, val cursorMc: Float = 1.2f, val cursorBeta: Float = 6f,
  val regionMin: Float = 0.15f, val regionMax: Float = 0.85f, val clickRollbackMs: Long = 80
)
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/PointerEngine.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class PointerEngine(private val cfg: GestureConfig) {
  private val filt = OneEuro2(cfg.cursorMc, cfg.cursorBeta)
  private var cx = 0.5f; private var cy = 0.5f; private var shown = false
  private val hist = ArrayDeque<Triple<Long, Float, Float>>()
  private var pinchStart = -1L; private var clicked = false
  private var anchorY = -1f; private var lastDir = 0; private var lastScrollT = -1L
  private fun map(v: Float) = ((v - cfg.regionMin) / (cfg.regionMax - cfg.regionMin)).coerceIn(0f, 1f)
  fun move(t: Long, x: Float, y: Float): List<Ev> {
    val (fx, fy) = filt.f(map(x), map(y), t)
    if (!shown || abs(fx - cx) > cfg.deadZone || abs(fy - cy) > cfg.deadZone) { cx = fx; cy = fy; shown = true }
    hist.addLast(Triple(t, cx, cy)); while (hist.isNotEmpty() && t - hist.first().first > 400) hist.removeFirst()
    pinchStart = -1; clicked = false
    return listOf(Ev.Pointer(cx, cy))
  }
  fun pinch(t: Long): List<Ev> {
    if (pinchStart < 0) { pinchStart = t; clicked = false }
    if (!clicked && t - pinchStart >= 40) {
      clicked = true
      val p = hist.firstOrNull { it.first >= t - cfg.clickRollbackMs } ?: hist.lastOrNull()
      return listOf(Ev.Click(p?.second ?: cx, p?.third ?: cy))
    }
    return emptyList()
  }
  fun scroll(t: Long, py: Float): List<Ev> {
    if (anchorY < 0) { anchorY = py; return emptyList() }
    val dy = py - anchorY
    if (abs(dy) >= cfg.scrollStep) {
      val dir = if (dy > 0) 1 else -1
      val opp = lastDir != 0 && dir != lastDir && t - lastScrollT < cfg.scrollOppMs
      anchorY = py
      if (!opp) { lastDir = dir; lastScrollT = t; return listOf(Ev.Scroll(dy)) }
    }
    return emptyList()
  }
  fun release() { shown = false; filt.reset(); hist.clear(); pinchStart = -1; clicked = false; anchorY = -1f }
  fun reset() { release(); cx = 0.5f; cy = 0.5f }
}
'''

FILES["gestures/src/main/kotlin/com/abdul3ziz/aircontrol/gestures/GestureEngine.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

import kotlin.math.abs

class GestureEngine(val cfg: GestureConfig = GestureConfig()) {
  private val traj = ArrayDeque<Triple<Long, Float, Float>>()
  private var lastSeen = -1L; private var lastHandT = -1L; private var lastFire = -1L
  private var lastSwipe: Dir? = null; private var lastSwipeT = -1L
  private var heldPose: Pose? = null; private var heldSince = 0L; private var latched = false
  private var pinched = false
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
    fpsNow = cfg.activeFps; lastSeen = t; lastHandT = t
    val pose = HandMath.pose(f, cfg.pinchClose, cfg.pinchOpen, pinched)
    lastPose = pose; pinched = pose == Pose.PINCH
    val (px, py) = HandMath.palm(f)
    traj.addLast(Triple(t, px, py))
    while (traj.isNotEmpty() && t - traj.first().first > cfg.swipeMaxMs) traj.removeFirst()
    when (pose) {
      Pose.INDEX -> { out.addAll(ptr.move(t, f.lm[8].x, f.lm[8].y)); traj.clear(); unlatch() }
      Pose.TWO -> { out.addAll(ptr.scroll(t, py)); traj.clear(); unlatch() }
      Pose.PINCH -> { out.addAll(ptr.pinch(t)); traj.clear(); unlatch() }
      else -> {
        ptr.release()
        val vel = velocity(t)
        if (pose == Pose.PALM || pose == Pose.FIST || pose == Pose.THUMB_UP || pose == Pose.THUMB_DOWN) {
          if (heldPose != pose) { heldPose = pose; heldSince = t; latched = false }
          holdProgress = ((t - heldSince).toFloat() / cfg.holdMs).coerceIn(0f, 1f)
          if (!latched && t - heldSince >= cfg.holdMs && vel <= cfg.holdMaxVel && t - lastFire >= cfg.cooldownMs) {
            out.add(Ev.Hold(pose)); latched = true; lastFire = t
          }
        } else { heldPose = null; latched = false; holdProgress = 0f }
        if (traj.size >= 3) {
          val (t0, x0, y0) = traj.first()
          val dx = px - x0; val dy = py - y0; val dt = (t - t0) / 1000f
          if (dt > 0.05f) {
            val ax = abs(dx); val ay = abs(dy); var d: Dir? = null
            if (ax >= cfg.swipeMinDist && ax >= ay * cfg.axisDom && ax / dt >= cfg.swipeMinVel) d = if (dx > 0) Dir.RIGHT else Dir.LEFT
            else if (ay >= cfg.swipeMinDist && ay >= ax * cfg.axisDom && ay / dt >= cfg.swipeMinVel) d = if (dy > 0) Dir.DOWN else Dir.UP
            if (d != null && t - lastFire >= cfg.cooldownMs && !suppressed(d, t)) {
              out.add(Ev.Swipe(d)); lastFire = t; lastSwipe = d; lastSwipeT = t; traj.clear()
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
  private fun softReset() { traj.clear(); heldPose = null; latched = false; pinched = false; ptr.reset(); lastSeen = -1; lastPose = null }
}
'''

FILES["gestures/src/test/kotlin/com/abdul3ziz/aircontrol/gestures/EngineTest.kt"] = r'''package com.abdul3ziz.aircontrol.gestures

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
'''

FILES["app/build.gradle.kts"] = r'''plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.compose")
  id("org.jetbrains.kotlin.plugin.serialization")
}
android {
  namespace = "com.abdul3ziz.aircontrol"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.abdul3ziz.aircontrol"
    minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "0.9.0"
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
  }
  signingConfigs {
    create("release") {
      val ks = System.getenv("KEYSTORE_PATH")
      if (ks != null) {
        storeFile = file(ks)
        storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS")
        keyPassword = System.getenv("KEY_PASSWORD")
      }
    }
  }
  buildTypes {
    release {
      isMinifyEnabled = false
      if (System.getenv("KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  buildFeatures { compose = true }
  packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
  lint { abortOnError = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api") } }
dependencies {
  implementation(project(":gestures"))
  implementation(platform("androidx.compose:compose-bom:2025.05.00"))
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.compose.ui:ui-tooling-preview")
  debugImplementation("androidx.compose.ui:ui-tooling")
  implementation("androidx.activity:activity-compose:1.10.1")
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("androidx.core:core-ktx:1.16.0")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
  implementation("androidx.datastore:datastore-preferences:1.1.3")
  implementation("androidx.camera:camera-core:1.4.1")
  implementation("androidx.camera:camera-camera2:1.4.1")
  implementation("androidx.camera:camera-lifecycle:1.4.1")
  implementation("androidx.camera:camera-view:1.4.1")
  implementation("com.google.mediapipe:tasks-vision:0.10.20")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
}
'''

FILES["app/proguard-rules.pro"] = r'''-keep class com.google.mediapipe.** { *; }
'''

FILES["app/src/main/AndroidManifest.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" xmlns:tools="http://schemas.android.com/tools">
  <uses-permission android:name="android.permission.CAMERA" />
  <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
  <uses-permission android:name="android.permission.FOREGROUND_SERVICE_CAMERA" />
  <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
  <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
  <uses-permission android:name="android.permission.VIBRATE" />
  <uses-permission android:name="android.permission.INTERNET" tools:node="remove" />
  <uses-feature android:name="android.hardware.camera.front" android:required="true" />
  <queries>
    <intent>
      <action android:name="android.intent.action.MAIN" />
      <category android:name="android.intent.category.LAUNCHER" />
    </intent>
  </queries>
  <application android:name=".AirApp" android:allowBackup="false" android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher" android:label="@string/app_name" android:supportsRtl="true" android:theme="@style/Theme.Air">
    <activity android:name=".MainActivity" android:exported="true" android:launchMode="singleTask">
      <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
      </intent-filter>
    </activity>
    <service android:name=".service.AirService" android:exported="false" android:foregroundServiceType="camera" />
    <service android:name=".a11y.AirAccessibility" android:exported="true" android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
      <intent-filter>
        <action android:name="android.accessibilityservice.AccessibilityService" />
      </intent-filter>
      <meta-data android:name="android.accessibilityservice" android:resource="@xml/accessibility_config" />
    </service>
    <service android:name="androidx.appcompat.app.AppLocalesMetadataHolderService" android:enabled="false" android:exported="false">
      <meta-data android:name="autoStoreLocales" android:value="true" />
    </service>
  </application>
</manifest>
'''

FILES["app/src/main/res/xml/accessibility_config.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
  android:accessibilityEventTypes="typeWindowStateChanged"
  android:accessibilityFeedbackType="feedbackGeneric"
  android:notificationTimeout="100"
  android:canPerformGestures="true"
  android:canRetrieveWindowContent="false"
  android:description="@string/a11y_desc" />
'''

FILES["app/src/main/res/values/themes.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
  <style name="Theme.Air" parent="Theme.AppCompat.DayNight.NoActionBar" />
</resources>
'''

FILES["app/src/main/res/values/colors.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
  <color name="ic_bg">#1B1F3B</color>
</resources>
'''

FILES["app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@color/ic_bg" />
  <foreground android:drawable="@drawable/ic_launcher_fg" />
</adaptive-icon>
'''

FILES["app/src/main/res/drawable/ic_launcher_fg.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
  <path android:fillColor="#FFFFFF" android:pathData="M41,34 h6 v30 h-6 z M50,28 h6 v36 h-6 z M59,30 h6 v34 h-6 z M68,36 h6 v28 h-6 z M38,60 h36 v8 a18,18 0 0 1 -36,0 z M30,54 l10,10 -7,7 -10,-10 z" />
</vector>
'''

FILES["app/src/main/res/drawable/ic_stat.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="108" android:viewportHeight="108">
  <path android:fillColor="#FFFFFF" android:pathData="M41,34 h6 v30 h-6 z M50,28 h6 v36 h-6 z M59,30 h6 v34 h-6 z M68,36 h6 v28 h-6 z M38,60 h36 v8 a18,18 0 0 1 -36,0 z M30,54 l10,10 -7,7 -10,-10 z" />
</vector>
'''

FILES[".github/workflows/build.yml"] = r'''name: Build APK
on:
  push:
    branches: [main, master]
  workflow_dispatch:
permissions:
  contents: write
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Generate project (first run only)
        run: |
          if [ ! -f bootstrap.py ] || [ ! -f core_files.py ] || [ ! -f air_files.py ]; then
            echo "Waiting for bootstrap.py, core_files.py, air_files.py to be uploaded."
            exit 0
          fi
          if [ ! -f .materialized ]; then
            python3 bootstrap.py
            touch .materialized
            git config user.name "github-actions[bot]"
            git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
            git add -A
            git commit -m "Materialize project from bootstrap"
            git push
          fi
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: 8.11.1
      - name: Download MediaPipe hand model (verified)
        run: |
          if [ ! -d app ]; then echo "Project not generated yet"; exit 0; fi
          mkdir -p app/src/main/assets
          curl -fsSL -o app/src/main/assets/hand_landmarker.task https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task
          echo "fbc2a30080c3c557093b5ddfc334698132eb341044ccee322ccf8bcf3607cde1  app/src/main/assets/hand_landmarker.task" | sha256sum -c -
      - name: Gesture engine unit tests
        run: |
          if [ -d app ]; then gradle :gestures:test --no-daemon; fi
      - name: Build debug APK
        run: |
          if [ -d app ]; then gradle :app:assembleDebug --no-daemon; fi
      - name: Build signed release APK
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: |
          if [ -d app ] && [ -n "$KEYSTORE_BASE64" ]; then
            echo "$KEYSTORE_BASE64" | base64 -d > /tmp/release.keystore
            export KEYSTORE_PATH=/tmp/release.keystore
            gradle :app:assembleRelease --no-daemon
          else
            echo "Release skipped (no signing secrets yet). Run 'Generate Release Key' once."
          fi
      - uses: actions/upload-artifact@v4
        if: ${{ hashFiles('app/build/outputs/apk/debug/*.apk') != '' }}
        with:
          name: Abdul3ziz-AirControl-debug
          path: app/build/outputs/apk/debug/*.apk
      - uses: actions/upload-artifact@v4
        if: ${{ hashFiles('app/build/outputs/apk/release/*.apk') != '' }}
        with:
          name: Abdul3ziz-AirControl-release
          path: app/build/outputs/apk/release/*.apk
'''

FILES[".github/workflows/release-key.yml"] = r'''name: Generate Release Key (run once)
on: workflow_dispatch
jobs:
  key:
    runs-on: ubuntu-latest
    steps:
      - name: Generate keystore
        run: |
          KP=$(openssl rand -hex 16)
          keytool -genkeypair -v -keystore aircontrol.keystore -alias aircontrol -keyalg RSA -keysize 2048 -validity 10000 -storepass "$KP" -keypass "$KP" -dname "CN=Abdul3ziz Air Control, O=Abdul3ziz, C=SA"
          mkdir out
          cp aircontrol.keystore out/
          B64=$(base64 -w0 aircontrol.keystore)
          printf 'KEYSTORE_BASE64\n%s\n\nKEYSTORE_PASSWORD\n%s\n\nKEY_ALIAS\naircontrol\n\nKEY_PASSWORD\n%s\n' "$B64" "$KP" "$KP" > out/secrets.txt
          cat > out/README-AR.txt <<'EOF'
          مفتاح إصدار Abdul3ziz Air Control
          1) افتح secrets.txt وانسخ القيم الأربع.
          2) في مستودعك: Settings > Secrets and variables > Actions > New repository secret
             أنشئ أربعة أسرار بالأسماء نفسها تماما:
             KEYSTORE_BASE64 , KEYSTORE_PASSWORD , KEY_ALIAS , KEY_PASSWORD
          3) احتفظ بنسخة من aircontrol.keystore و secrets.txt في مكان آمن.
             فقدان المفتاح يعني عدم القدرة على تحديث التطبيق فوق نفسه مستقبلا.
          4) شغل Build APK من تبويب Actions ليبنى APK موقع.
          EOF
      - uses: actions/upload-artifact@v4
        with:
          name: RELEASE-KEY-BACKUP
          path: out/
          retention-days: 90
'''

FILES["README.md"] = r'''# Abdul3ziz Air Control

تحكّم كامل بالهاتف بإيماءات اليد في الهواء عبر الكاميرا الأمامية — دون لمس الشاشة ودون Root.
كل المعالجة محلية على الجهاز، والتطبيق **بلا صلاحية إنترنت** ولا يحفظ إطارات الكاميرا.

## البناء (هاتف فقط، عبر GitHub Actions)
1. أنشئ مستودعاً جديداً على GitHub.
2. ارفع `bootstrap.py` و `core_files.py` و `air_files.py` إلى جذر المستودع (Upload files).
3. أنشئ الملف `.github/workflows/build.yml` بمحتواه المرفق (Create new file واكتب المسار كاملاً).
4. افتح تبويب Actions وشغّل **Build APK**. أول تشغيل يولّد المشروع كاملاً ويدفعه للمستودع ثم يبني APK.
5. حمّل الـAPK من Artifacts وثبّته على الهاتف.

## مفتاح الإصدار (مرة واحدة)
شغّل **Generate Release Key** من Actions، حمّل artifact واحفظ `aircontrol.keystore` و`secrets.txt`،
ثم أضف الأسرار الأربعة في Settings > Secrets and variables > Actions. بعدها يُبنى APK موقّع.

## الصلاحيات
- الكاميرا: كشف اليد.
- الإشعارات: إشعار دائم أثناء التشغيل مع زر إيقاف.
- إمكانية الوصول: تنفيذ الأوامر التي تختارها فقط (لا تقرأ محتوى الشاشة). على Android 13+ فعّل «السماح بالإعدادات المقيّدة» أولاً.
- تجاهل تحسين البطارية: لمنع قتل الخدمة على أجهزة الشركات.

## ملاحظات وقيود
- تتوقف الكاميرا عند إطفاء الشاشة وتعود عند الفتح (قيد نظامي وليس تحايلاً).
- إذا استخدم تطبيق آخر الكاميرا (تصوير/مكالمة) يتوقف التعرف مؤقتاً ثم يستأنف.
- بعض النوافذ المحمية (بنكية/FLAG_SECURE) قد ترفض الحقن؛ يظهر تنبيه بدل الانهيار.
- التوزيع APK مباشر وليس عبر Google Play (سياسة المتجر تقيّد AccessibilityService).

## التطوير
بعد أول بناء تصبح الشجرة العادية هي المصدر؛ عدّل الملفات مباشرة. `bootstrap.py` هو المولّد الأولي.
الاختبارات: `gradle :gestures:test` (تعمل في CI). minSdk 26، ARM64 + ARMv7.

## التراخيص
الكود MIT. MediaPipe Apache-2.0. نموذج اليد Apache-2.0 (Google). أنماط معمارية مستلهمة من GestureControl (MIT).
'''

try:
    from core_files import FILES as CORE
    FILES.update(CORE)
except ImportError:
    print("WARNING: core_files.py is missing next to bootstrap.py")
try:
    from air_files import FILES as AIR
    FILES.update(AIR)
except ImportError:
    print("WARNING: air_files.py is missing next to bootstrap.py")

def main():
    n = 0
    for path, content in FILES.items():
        full = os.path.join(ROOT, path)
        d = os.path.dirname(full)
        if d:
            os.makedirs(d, exist_ok=True)
        with open(full, "w", encoding="utf-8", newline="\n") as f:
            f.write(content)
        n += 1
    print("Generated", n, "files into", os.path.abspath(ROOT))

if __name__ == "__main__":
    main()
