package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.data.Defaults
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.GestureId
import com.abdul3ziz.aircontrol.data.Recorder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun hasCam(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

fun gestureEmoji(g: GestureId) = when (g) {
  GestureId.SWIPE_UP -> "⬆"; GestureId.SWIPE_DOWN -> "⬇"; GestureId.SWIPE_LEFT -> "⬅"; GestureId.SWIPE_RIGHT -> "➡"
  GestureId.PALM -> "🖐"; GestureId.FIST -> "✊"; GestureId.THUMB_UP -> "👍"; GestureId.THUMB_DOWN -> "👎"
  GestureId.INDEX -> "☝"; GestureId.TWO -> "✌"; GestureId.PINCH -> "🤏"; GestureId.TOUCH_MIDDLE, GestureId.TOUCH_RING, GestureId.TOUCH_PINKY -> "👌"; GestureId.FACE -> "😀"
}

private val CONNECTIONS = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 0 to 5, 5 to 6, 6 to 7, 7 to 8, 5 to 9, 9 to 10, 10 to 11, 11 to 12, 9 to 13, 13 to 14, 14 to 15, 15 to 16, 13 to 17, 17 to 18, 18 to 19, 19 to 20, 0 to 17)

@Composable
fun Home(go: (String) -> Unit) {
  val ctx = LocalContext.current
  val act = ctx as? MainActivity
  val running by Bus.running.collectAsState(); val paused by Bus.paused.collectAsState()
  val a11y by Bus.a11y.collectAsState(); val cam by Bus.camState.collectAsState()
  val hand by Bus.hand.collectAsState(); val fps by Bus.fps.collectAsState()
  val lastG by Bus.lastGesture.collectAsState(); val lastA by Bus.lastAction.collectAsState()
  val prof by Bus.activeProfile.collectAsState(); val pkg by Bus.activePkg.collectAsState()
  var camOk by remember { mutableStateOf(hasCam(ctx)) }
  val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camOk = it }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(Modifier.fillMaxWidth().padding(top = 14.dp)) {
      Column(Modifier.padding(14.dp)) {
        StatusRow(stringResource(R.string.status), stringResource(if (running) (if (paused) R.string.paused else R.string.running) else R.string.stopped), running && !paused)
        StatusRow(stringResource(R.string.a11y_perm), stringResource(if (a11y) R.string.granted else R.string.not_granted), a11y)
        StatusRow(stringResource(R.string.camera_perm), stringResource(if (camOk) R.string.granted else R.string.not_granted), camOk)
        StatusRow(stringResource(R.string.cam_state), locKey("cam_" + cam))
        StatusRow(stringResource(R.string.hand_state), stringResource(if (hand) R.string.hand_found else R.string.hand_none), hand)
        StatusRow(stringResource(R.string.active_profile), prof.ifEmpty { stringResource(R.string.none) })
        StatusRow(stringResource(R.string.current_app), pkg.ifEmpty { "-" })
        StatusRow("FPS", fps.toString())
        StatusRow(stringResource(R.string.last_gesture), if (lastG.isEmpty()) "-" else gestureEmoji(GestureId.valueOf(lastG)) + " " + locKey("g_" + lastG.lowercase()))
        StatusRow(stringResource(R.string.last_action), if (lastA.isEmpty()) "-" else locKey("a_" + lastA.lowercase()))
      }
    }
    Button(onClick = {
      when {
        running -> act?.stopAir()
        !camOk -> camL.launch(Manifest.permission.CAMERA)
        !a11y -> go("privacy")
        else -> act?.startAir()
      }
    }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp)) {
      Text(stringResource(if (running) R.string.stop else R.string.start), style = MaterialTheme.typography.titleMedium)
    }
    if (running) OutlinedButton(onClick = { Bus.togglePause() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
      Text(stringResource(if (paused) R.string.resume else R.string.pause))
    }
    if (!a11y) TextButton(onClick = { go("privacy") }) { Text(stringResource(R.string.a11y_needed)) }
    Text(stringResource(R.string.bubble_hint), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
fun Debug() {
  val ctx = LocalContext.current
  val frame by Bus.frame.collectAsState(); val fps by Bus.fps.collectAsState()
  val pose by Bus.pose.collectAsState(); val pinch by Bus.pinch.collectAsState()
  val hs by Bus.handSize.collectAsState(); val cam by Bus.camState.collectAsState()
  val rec by Recorder.recording.collectAsState()
  DisposableEffect(Unit) { Bus.debugOpen.value = true; onDispose { Bus.debugOpen.value = false; Bus.previewProvider.value = null } }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Text(stringResource(R.string.debug_title), style = MaterialTheme.typography.titleLarge)
    val running by Bus.running.collectAsState()
    if (!running && hasCam(ctx)) Button(onClick = { (ctx as? MainActivity)?.startAir() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.start)) }
    Box(Modifier.fillMaxWidth().height(340.dp).padding(top = 8.dp)) {
      AndroidView(factory = { c -> PreviewView(c).also { Bus.previewProvider.value = it.surfaceProvider } }, modifier = Modifier.fillMaxSize())
      Canvas(Modifier.fillMaxSize()) {
        val f = frame ?: return@Canvas
        val w = size.width; val h = size.height
        for ((a, b) in CONNECTIONS) drawLine(Color(0xFF6DD5C8), Offset(f.lm[a].x * w, f.lm[a].y * h), Offset(f.lm[b].x * w, f.lm[b].y * h), 3f)
        for (p in f.lm) drawCircle(Color(0xFF43A047), 6f, Offset(p.x * w, p.y * h))
      }
    }
    Card(Modifier.fillMaxWidth().padding(top = 10.dp)) {
      Column(Modifier.padding(12.dp)) {
        StatusRow("FPS", fps.toString()); StatusRow(stringResource(R.string.cam_state), locKey("cam_" + cam))
        StatusRow(stringResource(R.string.pose), pose); StatusRow(stringResource(R.string.pinch_dist), "%.2f".format(pinch))
        StatusRow(stringResource(R.string.hand_size), "%.2f".format(hs))
      }
    }
    Button(onClick = { if (rec) Recorder.stop() else Recorder.start(ctx) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
      Text(stringResource(if (rec) R.string.stop_record else R.string.record))
    }
    Text(stringResource(R.string.record_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Recorder.lastFile?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
  }
}

@Composable
fun Gestures() {
  val profiles by App.store.profiles.collectAsState(initial = Defaults.profiles())
  var sel by remember { mutableStateOf(0) }
  val scope = rememberCoroutineScope()
  val safeSel = sel.coerceIn(0, (profiles.size - 1).coerceAtLeast(0))
  val prof = profiles.getOrNull(safeSel) ?: return
  Column(Modifier.fillMaxSize().padding(16.dp)) {
    Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.guide_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    DropRow(stringResource(R.string.profile), profiles.mapIndexed { i, p -> i.toString() to p.name }, safeSel.toString()) { sel = it.toInt() }
    LazyColumn(Modifier.weight(1f)) {
      items(GestureId.entries.toList()) { g ->
        val cur = prof.map[g.name] ?: Defaults.map[g.name] ?: "NONE"
        var exp by remember(g, safeSel) { mutableStateOf(false) }
        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
          Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(gestureEmoji(g), style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
              Text(locKey("g_" + g.name.lowercase()), style = MaterialTheme.typography.titleSmall)
              Text(locKey("gd_" + g.name.lowercase()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
              TextButton(onClick = { exp = true }) { Text(locKey("a_" + cur.lowercase())) }
              DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
                actionsFor(g).forEach { a ->
                  DropdownMenuItem(text = { Text(locKey("a_" + a.name.lowercase())) }, onClick = {
                    exp = false
                    scope.launch {
                      val list = profiles.toMutableList()
                      list[safeSel] = list[safeSel].copy(map = list[safeSel].map + (g.name to a.name))
                      App.store.setProfiles(list)
                    }
                  })
                }
              }
            }
          }
        }
      }
    }
  }
}

fun actionsFor(g: GestureId): List<ActionId> = when (g) {
  GestureId.INDEX -> listOf(ActionId.CURSOR, ActionId.NONE)
  GestureId.TWO -> listOf(ActionId.SCROLL, ActionId.NONE)
  else -> listOf(ActionId.LIKE, ActionId.NEXT_VIDEO, ActionId.PREV_VIDEO, ActionId.SWIPE_LEFT, ActionId.SWIPE_RIGHT, ActionId.PAUSE, ActionId.PLAY, ActionId.TOGGLE_PLAY, ActionId.VOL_UP, ActionId.VOL_DOWN, ActionId.BACK, ActionId.HOME, ActionId.RECENTS, ActionId.NOTIFS, ActionId.SCREENSHOT, ActionId.TAP_CENTER, ActionId.NONE)
}

@Composable
fun LogScreen() {
  val ctx = LocalContext.current
  val entries by EventLog.entries.collectAsState()
  var pending by remember { mutableStateOf("") }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    uri?.let { runCatching { ctx.contentResolver.openOutputStream(it)?.use { o -> o.write(pending.toByteArray()) } } }
  }
  val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
  Column(Modifier.fillMaxSize().padding(16.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
      Text(stringResource(R.string.log_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      TextButton(onClick = { EventLog.clear() }) { Text(stringResource(R.string.clear)) }
      TextButton(onClick = { pending = EventLog.export(); launcher.launch("aircontrol-log.json") }) { Text(stringResource(R.string.export)) }
    }
    if (entries.isEmpty()) Text(stringResource(R.string.no_logs), color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyColumn(Modifier.weight(1f)) {
      items(entries.reversed()) { e ->
        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
          Column(Modifier.padding(10.dp)) {
            Text(fmt.format(Date(e.t)) + "  " + locKey("g_" + e.gesture.lowercase()) + " ← " + locKey("a_" + e.action.lowercase()), style = MaterialTheme.typography.bodyMedium)
            Text(e.pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}
