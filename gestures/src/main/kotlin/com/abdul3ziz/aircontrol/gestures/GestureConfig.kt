package com.abdul3ziz.aircontrol.gestures

/** Distances are fractions of the frame height; swipe thresholds scale with the visible hand size. */
data class GestureConfig(
  val swipeSize: Float = 0.6f, val swipeMin: Float = 0.05f, val swipeMax: Float = 0.16f,
  val swipeMaxMs: Long = 450, val axisDom: Float = 1.6f, val straight: Float = 0.8f,
  val restMs: Long = 70, val cooldownMs: Long = 250, val oppSuppressMs: Long = 700,
  /** Resting this long after a swipe makes a swipe the other way a new command, not the hand returning. */
  val reverseRestMs: Long = 160,
  /** The same hold or touch coming back this soon is one flickering gesture, not a second one. */
  val refireMs: Long = 350,
  /** A fist (the screenshot by default) cannot act twice within this time. */
  val fistGapMs: Long = 1200,
  /** A hand smaller than this must show another pose before its fist counts. */
  val farHand: Float = 0.1f,
  val holdMs: Long = 500, val thumbMs: Long = 350, val touchMs: Long = 50, val lostToleranceMs: Long = 220,
  val pinchClose: Float = 0.32f, val pinchOpen: Float = 0.48f,
  val clickClose: Float = 0.38f, val clickOpen: Float = 0.52f,
  val idleAfterMs: Long = 3000, val activeFps: Int = 30, val idleFps: Int = 15,
  val handMin: Float = 0.025f, val handMax: Float = 1.2f,
  val scrollStep: Float = 0.07f, val scrollOppMs: Long = 500,
  val cursorMc: Float = 0.8f, val cursorBeta: Float = 16f,
  /** Fingertip travel, in hand sizes, that crosses the screen at a calm speed. */
  val reachX: Float = 1.7f, val reachY: Float = 2.2f,
  val stillSpeed: Float = 0.35f, val clickRollbackMs: Long = 100,
  val pointer: Boolean = true, val extras: Boolean = true, val swipes: Boolean = true
)
