package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import com.abdul3ziz.aircontrol.data.Settings
import androidx.compose.foundation.layout.Arrangement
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
import com.abdul3ziz.aircontrol.data.mapKey
import com.abdul3ziz.aircontrol.data.Recorder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun hasCam(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private val CONNECTIONS = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 0 to 5, 5 to 6, 6 to 7, 7 to 8, 5 to 9, 9 to 10, 10 to 11, 11 to 12, 9 to 13, 13 to 14, 14 to 15, 15 to 16, 13 to 17, 17 to 18, 18 to 19, 19 to 20, 0 to 17)

@Composable
fun Debug() {
  val ctx = LocalContext.current
  val frame by Bus.frame.collectAsState(); val fps by Bus.fps.collectAsState()
  val cam by Bus.camState.collectAsState(); val hand by Bus.hand.collectAsState(); val other by Bus.otherHand.collectAsState(); val handLeft by Bus.handLeft.collectAsState()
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
        StatusRow(stringResource(R.string.cam_state), locKey("cam_" + cam))
        StatusRow(stringResource(R.string.hand_state), if (handLeft == null) stringResource(R.string.hand_none) else stringResource(if (handLeft == true) R.string.left_found else R.string.right_found) + (if (other) " " + stringResource(R.string.hand_disabled) else ""), hand)
        StatusRow("FPS", fps.toString())
      }
    }
    Text(stringResource(R.string.test_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
  }
}

private val SWIPES = setOf(GestureId.SWIPE_UP, GestureId.SWIPE_DOWN, GestureId.SWIPE_LEFT, GestureId.SWIPE_RIGHT)

@Composable
fun Gestures() {
  val profiles by App.store.profiles.collectAsState(initial = Defaults.profiles())
  val s by App.store.settings.collectAsState(initial = Settings())
  var sel by rememberSaveable { mutableStateOf(-1) }
  var left by rememberSaveable { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  // -1 means every app: show the general mapping and write the choice into all profiles.
  val safeSel = sel.coerceIn(-1, profiles.size - 1)
  val prof = (if (safeSel < 0) profiles.firstOrNull { it.id == "general" } ?: profiles.firstOrNull() else profiles[safeSel]) ?: return
  val all = stringResource(R.string.all_apps)
  Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    LazyColumn(Modifier.weight(1f)) {
      item {
        Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
        Text(stringResource(R.string.guide_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DropRow(stringResource(R.string.apply_to), listOf("-1" to all) + profiles.mapIndexed { i, p -> i.toString() to p.name }, safeSel.toString()) { sel = it.toInt() }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          for (isLeft in listOf(false, true)) {
            val label = stringResource(if (isLeft) R.string.tab_left_hand else R.string.tab_right_hand)
            if (left == isLeft) Button(onClick = {}, modifier = Modifier.weight(1f)) { Text(label) }
            else OutlinedButton(onClick = { left = isLeft }, modifier = Modifier.weight(1f)) { Text(label) }
          }
        }
        val note = when {
          left && s.hands == "right" -> R.string.left_disabled_note
          !left && s.hands == "left" -> R.string.right_disabled_note
          !left -> R.string.swipes_are_left
          left && s.leftScope == "swipe" -> R.string.left_swipe_note
          else -> null
        }
        if (note != null) Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = if (note == R.string.swipes_are_left) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 4.dp))
        GestureCard("CLICK", stringResource(R.string.g_click), stringResource(if (s.cursorOn) R.string.gd_click else R.string.gd_click_off)) {
          Switch(checked = s.cursorOn, onCheckedChange = { on -> scope.launch { App.store.setSettings(s.copy(cursorOn = on)) } })
        }
      }
      // Swipes are the left hand's. The cursor has its own single switch above.
      items(GestureId.entries.filter { it != GestureId.INDEX && (left || it !in SWIPES) }) { g ->
        val key = mapKey(g, left)
        val cur = prof.map[key] ?: Defaults.map[g.name] ?: "NONE"
        var exp by remember(g, safeSel, left) { mutableStateOf(false) }
        GestureCard(g.name, locKey("g_" + g.name.lowercase()), locKey("gd_" + g.name.lowercase())) {
          Box {
            FilledTonalButton(onClick = { exp = true }) {
              Text(locKey("a_" + cur.lowercase()))
              Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
              actionsFor(g).forEach { a ->
                DropdownMenuItem(text = { Text(locKey("a_" + a.name.lowercase())) }, onClick = {
                  exp = false
                  scope.launch {
                    val list = profiles.mapIndexed { i, p -> if (safeSel < 0 || i == safeSel) p.copy(map = p.map + (key to a.name)) else p }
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

@Composable
private fun GestureCard(key: String, title: String, body: String, control: @Composable () -> Unit) {
  Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(20.dp)) {
    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(76.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(6.dp)) {
        GestureAnim(key, Modifier.fillMaxSize())
      }
      Column(Modifier.weight(1f).padding(start = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        control()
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
    Text(stringResource(R.string.log_auto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
