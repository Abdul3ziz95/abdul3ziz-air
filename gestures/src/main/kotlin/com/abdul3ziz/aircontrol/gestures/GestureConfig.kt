package com.abdul3ziz.aircontrol.gestures

/** Distances are fractions of the frame height; swipe thresholds scale with the visible hand size. */
data class GestureConfig(
  val swipeSize: Float = 0.8f, val swipeMin: Float = 0.065f, val swipeMax: Float = 0.22f,
  val swipeMaxMs: Long = 450, val axisDom: Float = 1.6f, val straight: Float = 0.8f,
  val restMs: Long = 90, val cooldownMs: Long = 250, val oppSuppressMs: Long = 900,
  val holdMs: Long = 500, val touchMs: Long = 50, val lostToleranceMs: Long = 220,
  val pinchClose: Float = 0.32f, val pinchOpen: Float = 0.48f,
  val idleAfterMs: Long = 3000, val activeFps: Int = 30, val idleFps: Int = 15,
  val handMin: Float = 0.03f, val handMax: Float = 1.2f,
  val scrollStep: Float = 0.07f, val scrollOppMs: Long = 500,
  val deadZone: Float = 0.006f, val cursorMc: Float = 1.2f, val cursorBeta: Float = 6f,
  val regionMin: Float = 0.15f, val regionMax: Float = 0.85f, val clickRollbackMs: Long = 100,
  val pointer: Boolean = true, val extras: Boolean = true
)
