package com.abdul3ziz.aircontrol.service

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.a11y.AirAccessibility
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.gestures.Dir

object Exec {
  fun swipe(d: Dir, dur: Long = 280) { AirAccessibility.instance?.swipe(d, dur) }
  fun scroll(dy: Float) { AirAccessibility.instance?.scroll(dy) }
  fun tap(x: Float, y: Float) { AirAccessibility.instance?.tap(x, y) }
  fun tapCenter() = tap(0.5f, 0.5f)
  fun global(a: ActionId) { AirAccessibility.instance?.global(a) }
  private fun am() = App.ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  fun volume(up: Boolean) {
    am().adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
  }
  fun media(play: Boolean?, fallbackTap: Boolean) {
    val a = am()
    val key = when (play) { true -> KeyEvent.KEYCODE_MEDIA_PLAY; false -> KeyEvent.KEYCODE_MEDIA_PAUSE; null -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE }
    a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
    a.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    if (fallbackTap) Handler(Looper.getMainLooper()).postDelayed({ if (!a.isMusicActive) tapCenter() }, 250)
  }
}
