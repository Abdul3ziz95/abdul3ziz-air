package com.abdul3ziz.aircontrol.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.data.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun clock(ms: Long): String {
  val s = (ms / 1000).coerceAtLeast(0)
  return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun Home(go: (String) -> Unit) {
  val ctx = LocalContext.current
  val act = ctx as? MainActivity
  val scope = rememberCoroutineScope()
  val s by App.store.settings.collectAsState(initial = Settings())
  val running by Bus.running.collectAsState(); val paused by Bus.paused.collectAsState()
  val a11y by Bus.a11y.collectAsState(); val cam by Bus.camState.collectAsState()
  val hand by Bus.hand.collectAsState()
  val other by Bus.otherHand.collectAsState()
  val lastG by Bus.lastGesture.collectAsState(); val lastA by Bus.lastAction.collectAsState()
  val end by Bus.sessionEnd.collectAsState()
  var camOk by remember { mutableStateOf(hasCam(ctx)) }
  val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camOk = it }
  var now by remember { mutableStateOf(System.currentTimeMillis()) }
  LaunchedEffect(end) { while (end > 0L) { now = System.currentTimeMillis(); delay(1000) } }

  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

    val glow = if (running && !paused) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)
      .background(Brush.verticalGradient(listOf(glow.copy(alpha = 0.22f), glow.copy(alpha = 0.06f))), RoundedCornerShape(28.dp))
      .padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      GestureAnim(if (running && lastG.isNotEmpty()) lastG else "PINCH", Modifier.size(128.dp))
      Text(stringResource(if (running) (if (paused) R.string.paused else R.string.running) else R.string.stopped), style = MaterialTheme.typography.titleLarge)
      if (running) {
        Text(if (end > 0L) clock(end - now) else stringResource(R.string.dur_open), style = MaterialTheme.typography.displaySmall, color = glow)
        Text(stringResource(if (other) R.string.wrong_hand else if (hand) R.string.hand_found_long else R.string.hand_show), style = MaterialTheme.typography.bodySmall)
        if (lastA.isNotEmpty()) Text(stringResource(R.string.last_action) + ": " + locKey("a_" + lastA.lowercase()), style = MaterialTheme.typography.bodySmall)
        if (cam == "error") Text(stringResource(R.string.cam_error), color = MaterialTheme.colorScheme.error)
      }
    }

    if (!running) {
      Text(stringResource(R.string.duration_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        fun choose(m: Int) { scope.launch { App.store.setSettings(App.store.settings.first().copy(sessionMin = m)) } }
        DurationCard(Icons.Filled.Timer, stringResource(R.string.dur_30), s.sessionMin == 30, Modifier.weight(1f)) { choose(30) }
        DurationCard(Icons.Filled.Schedule, stringResource(R.string.dur_60), s.sessionMin == 60, Modifier.weight(1f)) { choose(60) }
        DurationCard(Icons.Filled.AllInclusive, stringResource(R.string.dur_open), s.sessionMin == 0, Modifier.weight(1f)) { choose(0) }
      }
    }

    Button(onClick = {
      when {
        running -> act?.stopAir()
        !camOk -> camL.launch(Manifest.permission.CAMERA)
        !a11y -> go("privacy")
        else -> act?.startAir()
      }
    }, shape = RoundedCornerShape(20.dp),
      colors = if (running) ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White) else ButtonDefaults.buttonColors(),
      modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(60.dp)) {
      Icon(if (running) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
      Spacer(Modifier.width(8.dp))
      Text(stringResource(if (running) R.string.stop else R.string.start), style = MaterialTheme.typography.titleMedium)
    }
    if (running) OutlinedButton(onClick = { Bus.togglePause() }, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
      Icon(if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, null)
      Spacer(Modifier.width(8.dp))
      Text(stringResource(if (paused) R.string.resume else R.string.pause))
    }

    if (!a11y || !camOk) Card(Modifier.fillMaxWidth().padding(top = 14.dp)) {
      Column(Modifier.padding(14.dp)) {
        StatusRow(stringResource(R.string.a11y_perm), stringResource(if (a11y) R.string.granted else R.string.not_granted), a11y)
        StatusRow(stringResource(R.string.camera_perm), stringResource(if (camOk) R.string.granted else R.string.not_granted), camOk)
        if (!a11y) TextButton(onClick = { go("privacy") }) { Text(stringResource(R.string.a11y_needed)) }
      }
    }
    TextButton(onClick = { go("gestures") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
      Text(stringResource(R.string.customize_hint), textAlign = TextAlign.Center)
    }
  }
}

@Composable
private fun DurationCard(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, label = "bg")
  val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
  Box(modifier.height(104.dp)
    .background(bg, RoundedCornerShape(22.dp))
    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)), RoundedCornerShape(22.dp))
    .clickable(onClick = onClick).padding(8.dp), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(icon, null, tint = fg, modifier = Modifier.size(30.dp))
      Text(label, color = fg, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
  }
}
