package com.abdul3ziz.aircontrol.gestures

data class GestureConfig(
  val swipeMinDist: Float = 0.16f, val swipeMinVel: Float = 0.55f, val swipeMaxMs: Long = 600,
  val axisDom: Float = 1.5f, val oppSuppressMs: Long = 900,
  val holdMs: Long = 500, val holdMaxVel: Float = 0.30f,
  val cooldownMs: Long = 700, val lostToleranceMs: Long = 200,
  val pinchClose: Float = 0.30f, val pinchOpen: Float = 0.45f,
  val idleAfterMs: Long = 1000, val activeFps: Int = 24, val idleFps: Int = 8,
  val handMin: Float = 0.06f, val handMax: Float = 0.60f,
  val scrollStep: Float = 0.07f, val scrollOppMs: Long = 500,
  val deadZone: Float = 0.006f, val cursorMc: Float = 1.2f, val cursorBeta: Float = 6f,
  val regionMin: Float = 0.15f, val regionMax: Float = 0.85f, val clickRollbackMs: Long = 80,
  val pointer: Boolean = true, val palmHoldMs: Long = holdMs, val touchMs: Long = 60, val warmupMs: Long = 0
)
