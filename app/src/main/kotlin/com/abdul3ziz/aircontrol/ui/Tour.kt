package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.data.GestureId
import com.abdul3ziz.aircontrol.data.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val PRACTICE = listOf(
  GestureId.PINCH, GestureId.TOUCH_MIDDLE, GestureId.TOUCH_RING, GestureId.TOUCH_PINKY, GestureId.FACE,
  GestureId.SWIPE_UP, GestureId.SWIPE_DOWN, GestureId.PALM, GestureId.FIST, GestureId.THUMB_UP, GestureId.THUMB_DOWN)

/** First-run tour: intro, permissions, live practice of each gesture, then the buttons. */
@Composable
fun Tour() {
  val ctx = LocalContext.current
  val act = ctx as? MainActivity
  val scope = rememberCoroutineScope()
  val s by App.store.settings.collectAsState(initial = Settings())
  var step by rememberSaveable { mutableIntStateOf(0) }
  var cam by remember { mutableStateOf(hasCam(ctx)) }
  val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cam = it }
  val notifL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  val a11y by Bus.a11y.collectAsState()
  val running by Bus.running.collectAsState()
  val last = PRACTICE.size + 3
  val gesture = PRACTICE.getOrNull(step - 2)
  fun finish(start: Boolean) {
    Bus.practice.value = false
    if (start && hasCam(ctx)) act?.startAir() else act?.stopAir()
    scope.launch { App.store.setSettings(App.store.settings.first().copy(tourDone = true)) }
  }
  BackHandler(step > 0) { step-- }
  DisposableEffect(Unit) { onDispose { Bus.practice.value = false } }
  LaunchedEffect(gesture, cam) {
    Bus.detected.value = null
    Bus.practice.value = gesture != null
    if (gesture != null && cam && !Bus.running.value) act?.startAir()
    if (gesture != null) Bus.paused.value = false
  }
  Surface(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(progress = { (step + 1f) / (last + 1) }, modifier = Modifier.weight(1f))
        TextButton(onClick = { finish(false) }) { Text(stringResource(R.string.tour_skip)) }
      }
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        when {
          step == 0 -> Page("👋", stringResource(R.string.tour_hello), stringResource(R.string.tour_hello_body))
          step == 1 -> {
            Page("🔐", stringResource(R.string.tour_perms), stringResource(R.string.tour_perms_body))
            PermRow(stringResource(R.string.camera_perm), stringResource(R.string.camera_why), cam) { camL.launch(Manifest.permission.CAMERA) }
            PermRow(stringResource(R.string.a11y_perm), stringResource(R.string.a11y_why), a11y) { runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) } }
            if (!a11y) Text(stringResource(R.string.restricted_body), style = MaterialTheme.typography.bodySmall)
            if (android.os.Build.VERSION.SDK_INT >= 33 && !hasNotif(ctx)) TextButton(onClick = { notifL.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.notif_perm)) }
          }
          gesture != null -> {
            val name = gesture.name.lowercase()
            val detected by Bus.detected.collectAsState()
            val hand by Bus.hand.collectAsState()
            Page(gestureEmoji(gesture), locKey("g_" + name), locKey("gd_" + name))
            Text(stringResource(R.string.tour_does) + " " + locKey("tour_" + name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            val ok = detected == gesture.name
            Text(
              stringResource(when { !cam -> R.string.tour_need_cam; ok -> R.string.tour_done_ok; gesture == GestureId.FACE -> R.string.tour_try_face; hand -> R.string.tour_try; else -> R.string.tour_show_hand }),
              color = if (ok) Color(0xFF43A047) else MaterialTheme.colorScheme.onSurfaceVariant,
              style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
            if (!cam) Button(onClick = { camL.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.grant)) }
          }
          step == last - 1 -> {
            Page("🎛", stringResource(R.string.tour_buttons), stringResource(R.string.tour_buttons_body))
            SwitchRow(stringResource(R.string.cursor_enable), s.cursorOn) { scope.launch { App.store.setSettings(s.copy(cursorOn = it)) } }
            SwitchRow(stringResource(R.string.bubble_enable), s.bubbleOn) { scope.launch { App.store.setSettings(s.copy(bubbleOn = it)) } }
            SwitchRow(stringResource(R.string.face_enable), s.faceOn) { scope.launch { App.store.setSettings(s.copy(faceOn = it)) } }
          }
          else -> {
            Page("✅", stringResource(R.string.tour_ready), stringResource(R.string.tour_ready_body))
            if (!a11y) OutlinedButton(onClick = { step = 1 }) { Text(stringResource(R.string.a11y_needed)) }
          }
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (step > 0) OutlinedButton(onClick = { step-- }) { Text(stringResource(R.string.tour_back)) } else Text("")
        Button(onClick = { if (step < last) step++ else finish(true) }) { Text(stringResource(if (step < last) R.string.tour_next else R.string.start)) }
      }
    }
  }
}

@Composable
private fun Page(icon: String, title: String, body: String) {
  Text(icon, fontSize = 64.sp)
  Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
  Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 12.dp))
}
