package com.abdul3ziz.aircontrol

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.abdul3ziz.aircontrol.service.AirService
import com.abdul3ziz.aircontrol.ui.AirTheme
import com.abdul3ziz.aircontrol.ui.AppHost

class MainActivity : AppCompatActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (AppCompatDelegate.getApplicationLocales().isEmpty) AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
    enableEdgeToEdge()
    setContent { AirTheme { AppHost() } }
  }
  fun startAir() { ContextCompat.startForegroundService(this, Intent(this, AirService::class.java)) }
  fun stopAir() { startService(Intent(this, AirService::class.java).setAction("STOP")) }
}
