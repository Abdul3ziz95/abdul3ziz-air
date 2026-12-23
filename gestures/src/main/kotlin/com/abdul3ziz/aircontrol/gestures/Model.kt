package com.abdul3ziz.aircontrol.gestures

data class Lm(val x: Float, val y: Float, val z: Float = 0f)
data class HandFrame(val lm: List<Lm>, val right: Boolean, val t: Long, val world: List<Lm>? = null)
enum class Dir { UP, DOWN, LEFT, RIGHT }
enum class Pose { PALM, FIST, THUMB_UP, THUMB_DOWN, INDEX, TWO, PINCH, PINCH_MIDDLE, PINCH_RING, PINCH_PINKY, OTHER }
sealed class Ev {
  data class Swipe(val d: Dir) : Ev()
  data class Hold(val p: Pose) : Ev()
  data class Pointer(val x: Float, val y: Float) : Ev()
  data class Click(val x: Float, val y: Float) : Ev()
  data class Scroll(val dy: Float) : Ev()
  data class Touch(val p: Pose) : Ev()
  object Lost : Ev()
}
