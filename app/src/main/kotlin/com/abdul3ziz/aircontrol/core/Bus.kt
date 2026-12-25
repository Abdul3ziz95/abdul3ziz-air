package com.abdul3ziz.aircontrol.core

import androidx.camera.core.Preview
import com.abdul3ziz.aircontrol.gestures.HandFrame
import kotlinx.coroutines.flow.MutableStateFlow

object Bus {
  val running = MutableStateFlow(false)
  val paused = MutableStateFlow(false)
  val camState = MutableStateFlow("off")
  val hand = MutableStateFlow(false)
  val lastGesture = MutableStateFlow("")
  val lastAction = MutableStateFlow("")
  val fps = MutableStateFlow(0)
  val pose = MutableStateFlow("")
  val pinch = MutableStateFlow(0f)
  val handSize = MutableStateFlow(0f)
  val holdProgress = MutableStateFlow(0f)
  val activePkg = MutableStateFlow("")
  val activeProfile = MutableStateFlow("")
  val a11y = MutableStateFlow(false)
  val debugOpen = MutableStateFlow(false)
  val practice = MutableStateFlow(false)
  val detected = MutableStateFlow<String?>(null)
  val practiceCursor = MutableStateFlow(false)
  /** A hand is in view but it is not one of the enabled hands. */
  val otherHand = MutableStateFlow(false)
  /** Which hand is in view: true for the left one, null when there is none. */
  val handLeft = MutableStateFlow<Boolean?>(null)
  /** Wall-clock end of the timed session, 0 when it runs until stopped. */
  val sessionEnd = MutableStateFlow(0L)
  val bubbleHidden = MutableStateFlow(false)
  val cursor = MutableStateFlow<Triple<Float, Float, Boolean>?>(null)
  val clickFlash = MutableStateFlow(0L)
  val frame = MutableStateFlow<HandFrame?>(null)
  val previewProvider = MutableStateFlow<Preview.SurfaceProvider?>(null)
  fun togglePause() { paused.value = !paused.value }
}
