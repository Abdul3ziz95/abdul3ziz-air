# -*- coding: utf-8 -*-
FILES = {}

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/ui/App.kt"] = r'''package com.abdul3ziz.aircontrol.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.data.Settings

@Composable
fun AirTheme(content: @Composable () -> Unit) {
  val s by App.store.settings.collectAsState(initial = Settings())
  val dark = when (s.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
  val cs = if (dark) darkColorScheme(primary = Color(0xFF9AA2FF), secondary = Color(0xFF6DD5C8), background = Color(0xFF0F1120), surface = Color(0xFF171A2E))
  else lightColorScheme(primary = Color(0xFF4F46E5), secondary = Color(0xFF0D9488))
  MaterialTheme(colorScheme = cs, content = content)
}

@Composable
fun locKey(key: String): String {
  val c = LocalContext.current
  val id = remember(key) { c.resources.getIdentifier(key, "string", c.packageName) }
  return if (id != 0) stringResource(id) else key
}

@Composable
fun Section(t: String) { Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp)) }

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f)); Switch(checked = checked, onCheckedChange = onChange)
  }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, fmt: (Float) -> String, onChange: (Float) -> Unit) {
  Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    Row { Text(label, Modifier.weight(1f)); Text(fmt(value), color = MaterialTheme.colorScheme.primary) }
    Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
  }
}

@Composable
fun DropRow(label: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
  var exp by remember { mutableStateOf(false) }
  Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f))
    Box {
      TextButton(onClick = { exp = true }) { Text(options.firstOrNull { it.first == selected }?.second ?: selected) }
      DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
        options.forEach { (v, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { exp = false; onSelect(v) }) }
      }
    }
  }
}

@Composable
fun StatusRow(label: String, value: String, ok: Boolean? = null) {
  Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Text(value, color = when (ok) { true -> Color(0xFF43A047); false -> Color(0xFFE53935); null -> MaterialTheme.colorScheme.onSurface })
  }
}

@Composable
fun AppHost() {
  var screen by remember { mutableStateOf("home") }
  val back = remember { mutableStateListOf<String>() }
  val go: (String) -> Unit = { back.add(screen); screen = it }
  BackHandler(back.isNotEmpty()) { screen = back.removeAt(back.lastIndex) }
  val tabs = listOf(
    Triple("home", R.string.tab_home, Icons.Filled.Home),
    Triple("debug", R.string.tab_test, Icons.Filled.CameraAlt),
    Triple("gestures", R.string.tab_gestures, Icons.Filled.PanTool),
    Triple("profiles", R.string.tab_profiles, Icons.Filled.Apps),
    Triple("settings", R.string.tab_settings, Icons.Filled.Settings))
  Scaffold(bottomBar = {
    NavigationBar {
      tabs.forEach { (id, label, icon) ->
        NavigationBarItem(selected = screen == id, onClick = { back.clear(); screen = id }, icon = { Icon(icon, null) }, label = { Text(stringResource(label)) })
      }
    }
  }) { pad ->
    Box(Modifier.padding(pad).fillMaxSize()) {
      when (screen) {
        "home" -> Home(go)
        "debug" -> Debug()
        "gestures" -> Gestures()
        "profiles" -> Profiles()
        "settings" -> SettingsScreen(go)
        "privacy" -> Privacy()
        "log" -> LogScreen()
        "about" -> About()
      }
    }
  }
}
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/ui/Screens.kt"] = r'''package com.abdul3ziz.aircontrol.ui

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
  GestureId.INDEX -> "☝"; GestureId.TWO -> "✌"; GestureId.PINCH -> "🤏"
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
  GestureId.PINCH -> listOf(ActionId.CLICK, ActionId.TAP_CENTER, ActionId.NONE)
  else -> listOf(ActionId.NEXT_VIDEO, ActionId.PREV_VIDEO, ActionId.SWIPE_LEFT, ActionId.SWIPE_RIGHT, ActionId.PAUSE, ActionId.PLAY, ActionId.TOGGLE_PLAY, ActionId.VOL_UP, ActionId.VOL_DOWN, ActionId.BACK, ActionId.HOME, ActionId.RECENTS, ActionId.NOTIFS, ActionId.SCREENSHOT, ActionId.TAP_CENTER, ActionId.NONE)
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
'''

FILES["app/src/main/kotlin/com/abdul3ziz/aircontrol/ui/Editors.kt"] = r'''package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.data.Defaults
import com.abdul3ziz.aircontrol.data.Profile
import com.abdul3ziz.aircontrol.data.Settings
import kotlinx.coroutines.launch

fun hasNotif(c: Context) = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
fun batteryOk(c: Context) = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)
fun installedApps(c: Context): List<Pair<String, String>> {
  val pm = c.packageManager
  val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
  return pm.queryIntentActivities(i, 0).map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
}

@Composable
fun Profiles() {
  val profiles by App.store.profiles.collectAsState(initial = Defaults.profiles())
  val active by Bus.activeProfile.collectAsState()
  val scope = rememberCoroutineScope()
  var editing by remember { mutableStateOf<Profile?>(null) }
  fun save(p: Profile) { scope.launch { val l = profiles.toMutableList(); val i = l.indexOfFirst { it.id == p.id }; if (i >= 0) l[i] = p else l.add(p); App.store.setProfiles(l) } }
  Column(Modifier.fillMaxSize().padding(16.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(stringResource(R.string.profiles_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      Button(onClick = { editing = Profile("p" + System.currentTimeMillis(), "", emptyList(), Defaults.map) }) { Text(stringResource(R.string.add_profile)) }
    }
    Text(stringResource(R.string.profiles_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyColumn(Modifier.weight(1f)) {
      items(profiles, key = { it.id }) { p ->
        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
          Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                if (p.name == active) Text("  " + stringResource(R.string.active), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
              }
              Text(p.packages.size.toString() + " " + stringResource(R.string.packages), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = p.enabled, onCheckedChange = { save(p.copy(enabled = it)) })
            IconButton(onClick = { editing = p }) { Icon(Icons.Filled.Edit, null) }
          }
        }
      }
    }
  }
  editing?.let { p ->
    ProfileEditor(p, onSave = { save(it); editing = null }, onDelete = { scope.launch { App.store.setProfiles(profiles.filter { it.id != p.id }) }; editing = null }, onCancel = { editing = null })
  }
}

@Composable
fun ProfileEditor(p: Profile, onSave: (Profile) -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
  val ctx = LocalContext.current
  var name by remember { mutableStateOf(p.name) }
  var pkgs by remember { mutableStateOf(p.packages) }
  var fallback by remember { mutableStateOf(p.mediaTapFallback) }
  var picker by remember { mutableStateOf(false) }
  val apps = remember { installedApps(ctx) }
  AlertDialog(onDismissRequest = onCancel,
    confirmButton = { TextButton(onClick = { onSave(p.copy(name = name.ifBlank { "Profile" }, packages = pkgs, mediaTapFallback = fallback)) }) { Text(stringResource(R.string.save)) } },
    dismissButton = { Row { if (!Defaults.profiles().any { it.id == p.id }) TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }; TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } } },
    title = { Text(stringResource(R.string.edit_profile)) },
    text = {
      Column {
        TextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.profile_name)) }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = { picker = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(stringResource(R.string.select_apps) + " (" + pkgs.size + ")") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(stringResource(R.string.media_fallback), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
          Switch(checked = fallback, onCheckedChange = { fallback = it })
        }
      }
    })
  if (picker) AppPicker(apps, pkgs, onDone = { pkgs = it; picker = false }, onCancel = { picker = false })
}

@Composable
fun AppPicker(apps: List<Pair<String, String>>, selected: List<String>, onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
  var q by remember { mutableStateOf("") }
  var sel by remember { mutableStateOf(selected.toSet()) }
  val filtered = apps.filter { it.second.contains(q, true) || it.first.contains(q, true) }
  AlertDialog(onDismissRequest = onCancel,
    confirmButton = { TextButton(onClick = { onDone(sel.toList()) }) { Text(stringResource(R.string.save)) } },
    dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    title = { Text(stringResource(R.string.select_apps)) },
    text = {
      Column {
        TextField(value = q, onValueChange = { q = it }, label = { Text(stringResource(R.string.search)) }, modifier = Modifier.fillMaxWidth())
        LazyColumn(Modifier.height(380.dp)) {
          items(filtered, key = { it.first }) { (pkg, label) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = sel.contains(pkg), onCheckedChange = { sel = if (it) sel + pkg else sel - pkg })
              Column(Modifier.weight(1f)) { Text(label, style = MaterialTheme.typography.bodyMedium); Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
          }
        }
      }
    })
}

@Composable
fun SettingsScreen(go: (String) -> Unit) {
  val ctx = LocalContext.current
  val s by App.store.settings.collectAsState(initial = Settings())
  val latest by rememberUpdatedState(s)
  val scope = rememberCoroutineScope()
  fun up(f: (Settings) -> Settings) { scope.launch { App.store.setSettings(f(latest)) } }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
    Section(stringResource(R.string.general_sec))
    DropRow(stringResource(R.string.language), listOf("ar" to "العربية", "en" to "English", "system" to stringResource(R.string.system)), s.lang) {
      up { x -> x.copy(lang = it) }
      AppCompatDelegate.setApplicationLocales(if (it == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(it))
    }
    DropRow(stringResource(R.string.theme), listOf("system" to stringResource(R.string.system), "light" to stringResource(R.string.light), "dark" to stringResource(R.string.dark)), s.theme) { up { x -> x.copy(theme = it) } }
    SwitchRow(stringResource(R.string.only_selected), s.onlySelected) { up { x -> x.copy(onlySelected = it) } }
    SwitchRow(stringResource(R.string.haptics), s.haptics) { up { x -> x.copy(haptics = it) } }
    Section(stringResource(R.string.performance))
    SliderRow(stringResource(R.string.active_fps), s.activeFps.toFloat(), 12f..30f, 17, { it.toInt().toString() }) { v -> up { x -> x.copy(activeFps = v.toInt()) } }
    SliderRow(stringResource(R.string.idle_fps), s.idleFps.toFloat(), 4f..15f, 10, { it.toInt().toString() }) { v -> up { x -> x.copy(idleFps = v.toInt()) } }
    DropRow(stringResource(R.string.resolution), listOf("320" to "320×240", "480" to "480×360", "640" to "640×480"), s.resW.toString()) { up { x -> x.copy(resW = it.toInt(), resH = (it.toInt() * 3 / 4)) } }
    SwitchRow(stringResource(R.string.gpu), s.gpu) { up { x -> x.copy(gpu = it) } }
    SwitchRow(stringResource(R.string.low_light), s.lowLight) { up { x -> x.copy(lowLight = it) } }
    Section(stringResource(R.string.recognition))
    SliderRow(stringResource(R.string.sensitivity), s.sensitivity, 0.3f..0.7f, 7, { "%.1f".format(it) }) { v -> up { x -> x.copy(sensitivity = v) } }
    SliderRow(stringResource(R.string.swipe_dist), s.swipeDist, 0.15f..0.35f, 19, { "%.2f".format(it) }) { v -> up { x -> x.copy(swipeDist = v) } }
    SliderRow(stringResource(R.string.swipe_vel), s.swipeVel, 0.5f..1.5f, 19, { "%.1f".format(it) }) { v -> up { x -> x.copy(swipeVel = v) } }
    SliderRow(stringResource(R.string.hold_ms), s.holdMs.toFloat(), 300f..900f, 11, { it.toInt().toString() + "ms" }) { v -> up { x -> x.copy(holdMs = v.toInt()) } }
    SliderRow(stringResource(R.string.cooldown_ms), s.cooldownMs.toFloat(), 300f..1500f, 23, { it.toInt().toString() + "ms" }) { v -> up { x -> x.copy(cooldownMs = v.toInt()) } }
    SliderRow(stringResource(R.string.pinch_close), s.pinchClose, 0.2f..0.4f, 19, { "%.2f".format(it) }) { v -> up { x -> x.copy(pinchClose = v) } }
    SwitchRow(stringResource(R.string.mirror), s.mirror) { up { x -> x.copy(mirror = it) } }
    DropRow(stringResource(R.string.handedness), listOf("any" to stringResource(R.string.any_hand), "right" to stringResource(R.string.right_hand), "left" to stringResource(R.string.left_hand)), s.hand) { up { x -> x.copy(hand = it) } }
    SliderRow(stringResource(R.string.hand_min), s.handMin, 0.04f..0.15f, 10, { "%.2f".format(it) }) { v -> up { x -> x.copy(handMin = v) } }
    SliderRow(stringResource(R.string.hand_max), s.handMax, 0.3f..0.7f, 7, { "%.2f".format(it) }) { v -> up { x -> x.copy(handMax = v) } }
    Section(stringResource(R.string.cursor_sec))
    SliderRow(stringResource(R.string.dead_zone), s.deadZone, 0.002f..0.02f, 17, { "%.3f".format(it) }) { v -> up { x -> x.copy(deadZone = v) } }
    SliderRow(stringResource(R.string.smoothing), s.cursorMc, 0.5f..2f, 14, { "%.1f".format(it) }) { v -> up { x -> x.copy(cursorMc = v) } }
    SliderRow(stringResource(R.string.scroll_step), s.scrollStep, 0.04f..0.12f, 7, { "%.2f".format(it) }) { v -> up { x -> x.copy(scrollStep = v) } }
    Section(stringResource(R.string.bubble_sec))
    SwitchRow(stringResource(R.string.bubble_enable), s.bubble) { up { x -> x.copy(bubble = it) } }
    SliderRow(stringResource(R.string.bubble_size), s.bubbleSize.toFloat(), 40f..96f, 13, { it.toInt().toString() + "dp" }) { v -> up { x -> x.copy(bubbleSize = v.toInt()) } }
    SliderRow(stringResource(R.string.bubble_alpha), s.bubbleAlpha, 0.3f..1f, 13, { "%.1f".format(it) }) { v -> up { x -> x.copy(bubbleAlpha = v) } }
    Section(stringResource(R.string.more))
    OutlinedButton(onClick = { go("privacy") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.privacy_title)) }
    OutlinedButton(onClick = { go("log") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(stringResource(R.string.log_title)) }
    OutlinedButton(onClick = { go("about") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(stringResource(R.string.about_title)) }
  }
}

@Composable
fun Privacy() {
  val ctx = LocalContext.current
  val a11y by Bus.a11y.collectAsState()
  var cam by remember { mutableStateOf(hasCam(ctx)) }
  var notif by remember { mutableStateOf(hasNotif(ctx)) }
  var bat by remember { mutableStateOf(batteryOk(ctx)) }
  var restricted by remember { mutableStateOf(false) }
  val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cam = it }
  val notifL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notif = it }
  fun refresh() { cam = hasCam(ctx); notif = hasNotif(ctx); bat = batteryOk(ctx) }
  LaunchedEffect(Unit) { refresh() }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
      TextButton(onClick = { refresh() }) { Text(stringResource(R.string.refresh)) }
    }
    Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium)
    PermRow(stringResource(R.string.camera_perm), stringResource(R.string.camera_why), cam) { camL.launch(Manifest.permission.CAMERA) }
    PermRow(stringResource(R.string.notif_perm), stringResource(R.string.notif_why), notif) { if (Build.VERSION.SDK_INT >= 33) notifL.launch(Manifest.permission.POST_NOTIFICATIONS) else notif = true }
    PermRow(stringResource(R.string.a11y_perm), stringResource(R.string.a11y_why), a11y) { restricted = true; runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
    PermRow(stringResource(R.string.battery_perm), stringResource(R.string.battery_why), bat) { runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))) } }
    Text(stringResource(R.string.privacy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
  }
  if (restricted) AlertDialog(onDismissRequest = { restricted = false },
    confirmButton = { TextButton(onClick = { restricted = false; runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }) { Text(stringResource(R.string.open_settings)) } },
    dismissButton = { TextButton(onClick = { restricted = false }) { Text(stringResource(R.string.cancel)) } },
    title = { Text(stringResource(R.string.restricted_title)) },
    text = { Text(stringResource(R.string.restricted_body)) })
}

@Composable
fun PermRow(title: String, why: String, ok: Boolean, onGrant: () -> Unit) {
  Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (ok) Text(stringResource(R.string.granted), color = androidx.compose.ui.graphics.Color(0xFF43A047))
      else TextButton(onClick = onGrant) { Text(stringResource(R.string.grant)) }
    }
  }
}

@Composable
fun About() {
  val ctx = LocalContext.current
  val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.app_name) + " v" + ver, style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
    Text(stringResource(R.string.license_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
  }
}
'''

FILES["app/src/main/res/values/strings.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
  <string name="app_name">Abdul3ziz Air Control</string>
  <string name="a11y_desc">ينفّذ إيماءات السحب والنقر والتمرير التي تختارها للتحكم بالهاتف دون لمس الشاشة. لا يقرأ محتوى الشاشة ولا يرسل أي بيانات.</string>
  <string name="tab_home">الرئيسية</string>
  <string name="tab_test">اختبار</string>
  <string name="tab_gestures">الإيماءات</string>
  <string name="tab_profiles">الملفات</string>
  <string name="tab_settings">الإعدادات</string>
  <string name="subtitle">تحكّم بالهاتف بإيماءات يدك في الهواء عبر الكاميرا الأمامية — دون لمس الشاشة.</string>
  <string name="status">الحالة</string>
  <string name="running">يعمل</string>
  <string name="stopped">متوقف</string>
  <string name="paused">متوقف مؤقتاً</string>
  <string name="a11y_perm">إمكانية الوصول</string>
  <string name="camera_perm">الكاميرا</string>
  <string name="notif_perm">الإشعارات</string>
  <string name="battery_perm">تجاهل تحسين البطارية</string>
  <string name="granted">ممنوح</string>
  <string name="not_granted">غير ممنوح</string>
  <string name="grant">منح</string>
  <string name="refresh">تحديث</string>
  <string name="cam_state">الكاميرا</string>
  <string name="cam_off">مطفأة</string>
  <string name="cam_idle">خاملة</string>
  <string name="cam_active">نشطة</string>
  <string name="cam_error">خطأ/مشغولة</string>
  <string name="hand_state">اليد</string>
  <string name="hand_found">مكتشفة</string>
  <string name="hand_none">غير موجودة</string>
  <string name="active_profile">الملف النشط</string>
  <string name="none">لا شيء</string>
  <string name="current_app">التطبيق الحالي</string>
  <string name="last_gesture">آخر إيماءة</string>
  <string name="last_action">آخر أمر</string>
  <string name="start">تشغيل التحكم الهوائي</string>
  <string name="stop">إيقاف</string>
  <string name="pause">إيقاف مؤقت</string>
  <string name="resume">استئناف</string>
  <string name="a11y_needed">فعّل إمكانية الوصول أولاً</string>
  <string name="bubble_hint">الزر العائم: نقرة = إيقاف/استئناف، نقرة مزدوجة = إخفاء، ضغطة مطولة = فتح التطبيق، اسحبه لتحريكه.</string>
  <string name="debug_title">اختبار الكاميرا والتعرف</string>
  <string name="pose">الوضعية</string>
  <string name="pinch_dist">مسافة القرص</string>
  <string name="hand_size">حجم اليد</string>
  <string name="record">تسجيل النقاط</string>
  <string name="stop_record">إيقاف التسجيل</string>
  <string name="record_note">يسجّل إحداثيات نقاط اليد فقط (بدون صور) في ملف لمعايرة الحساسية. متوقف افتراضياً.</string>
  <string name="guide_title">دليل الإيماءات وتخصيصها</string>
  <string name="guide_sub">اختر ملفاً ثم اربط كل إيماءة بالأمر المناسب. اختر «لا شيء» لتعطيل إيماءة.</string>
  <string name="profile">الملف</string>
  <string name="log_title">سجل الأوامر</string>
  <string name="clear">مسح</string>
  <string name="export">تصدير</string>
  <string name="no_logs">لا توجد أحداث بعد.</string>
  <string name="profiles_title">ملفات التطبيقات</string>
  <string name="add_profile">إضافة</string>
  <string name="profiles_sub">يتبدّل الملف تلقائياً حسب التطبيق الظاهر. «عام» يُستخدم عندما لا يطابق أي تطبيق.</string>
  <string name="active">نشط</string>
  <string name="packages">تطبيقات</string>
  <string name="edit_profile">تعديل الملف</string>
  <string name="profile_name">اسم الملف</string>
  <string name="select_apps">اختيار التطبيقات</string>
  <string name="media_fallback">نقر وسط الشاشة إن لم يستجب المشغّل</string>
  <string name="save">حفظ</string>
  <string name="delete">حذف</string>
  <string name="cancel">إلغاء</string>
  <string name="search">بحث</string>
  <string name="settings_title">الإعدادات</string>
  <string name="general_sec">عام</string>
  <string name="language">اللغة</string>
  <string name="system">النظام</string>
  <string name="theme">المظهر</string>
  <string name="light">فاتح</string>
  <string name="dark">داكن</string>
  <string name="only_selected">الكاميرا تعمل فقط داخل التطبيقات المحددة</string>
  <string name="haptics">اهتزاز عند التنفيذ</string>
  <string name="performance">الأداء</string>
  <string name="active_fps">الإطارات عند وجود يد</string>
  <string name="idle_fps">الإطارات بدون يد</string>
  <string name="resolution">دقة التحليل</string>
  <string name="gpu">معالج الرسوميات (تجريبي)</string>
  <string name="low_light">وضع الإضاءة المنخفضة</string>
  <string name="recognition">التعرف</string>
  <string name="sensitivity">حساسية الكشف</string>
  <string name="swipe_dist">مسافة السحب</string>
  <string name="swipe_vel">سرعة السحب</string>
  <string name="hold_ms">مدة التثبيت</string>
  <string name="cooldown_ms">الانتظار بين الأوامر</string>
  <string name="pinch_close">عتبة القرص</string>
  <string name="mirror">الاتجاه كما أراه (مرآة)</string>
  <string name="handedness">اليد المستخدمة</string>
  <string name="any_hand">أي يد</string>
  <string name="right_hand">اليمنى</string>
  <string name="left_hand">اليسرى</string>
  <string name="hand_min">أصغر حجم يد</string>
  <string name="hand_max">أكبر حجم يد</string>
  <string name="cursor_sec">المؤشر</string>
  <string name="dead_zone">منطقة السكون</string>
  <string name="smoothing">نعومة المؤشر</string>
  <string name="scroll_step">خطوة التمرير</string>
  <string name="bubble_sec">الزر العائم</string>
  <string name="bubble_enable">إظهار الزر العائم</string>
  <string name="bubble_size">حجم الزر</string>
  <string name="bubble_alpha">شفافية الزر</string>
  <string name="more">المزيد</string>
  <string name="privacy_title">الخصوصية والصلاحيات</string>
  <string name="privacy_body">كل المعالجة تتم على جهازك. لا يحفظ التطبيق إطارات الكاميرا ولا يرسلها لأي خادم، والتطبيق بلا صلاحية إنترنت أصلاً.</string>
  <string name="camera_why">لاكتشاف اليد ونقاطها في الوقت الفعلي.</string>
  <string name="notif_why">إشعار دائم أثناء تشغيل الكاميرا مع زر إيقاف فوري.</string>
  <string name="a11y_why">لتنفيذ السحب والنقر والتمرير والأزرار العامة التي تختارها فقط.</string>
  <string name="battery_why">لمنع النظام من قتل الخدمة في الخلفية على أجهزة الشركات.</string>
  <string name="privacy_note">النموذج مضمّن داخل التطبيق. السجل محلي ويمكن تصديره يدوياً. تسجيل النقاط اختياري ولا يحفظ صوراً.</string>
  <string name="restricted_title">الإعدادات المقيّدة (Android 13+)</string>
  <string name="restricted_body">لأن التطبيق مثبّت خارج المتجر قد يكون مفتاح إمكانية الوصول مقفلاً. الحل: الإعدادات ← التطبيقات ← Abdul3ziz Air Control ← القائمة (⋮) ← «السماح بالإعدادات المقيّدة»، ثم عد وفعّل الخدمة.</string>
  <string name="open_settings">فتح الإعدادات</string>
  <string name="about_title">حول التطبيق</string>
  <string name="about_body">تحكم هوائي مستقل بالهاتف باستخدام MediaPipe Hand Landmarker وAccessibilityService. يعمل دون Root ومعالجة محلية بالكامل.</string>
  <string name="license_body">الكود: MIT. MediaPipe: Apache-2.0. نموذج اليد: Apache-2.0 (Google). استُلهمت بعض أنماط المعمارية من GestureControl (MIT).</string>
  <string name="needs_android11">يتطلب Android 11+</string>
  <string name="bubble_toggle">إظهار/إخفاء الزر</string>
  <string name="notif_stopped">متوقف</string>
  <string name="notif_paused">متوقف مؤقتاً</string>
  <string name="notif_error">الكاميرا مشغولة/خطأ</string>
  <string name="notif_active">التعرف نشط</string>
  <string name="notif_idle">خامل — افتح تطبيقاً مفعّلاً</string>
  <string name="g_swipe_up">تحريك اليد للأعلى</string>
  <string name="g_swipe_down">تحريك اليد للأسفل</string>
  <string name="g_swipe_left">تحريك اليد لليسار</string>
  <string name="g_swipe_right">تحريك اليد لليمين</string>
  <string name="g_palm">فتح راحة اليد</string>
  <string name="g_fist">إغلاق قبضة اليد</string>
  <string name="g_thumb_up">الإبهام للأعلى</string>
  <string name="g_thumb_down">الإبهام للأسفل</string>
  <string name="g_index">إشارة السبابة</string>
  <string name="g_two">إصبعان</string>
  <string name="g_pinch">ضم الإبهام والسبابة</string>
  <string name="gd_swipe_up">مرّر يدك بسرعة للأعلى.</string>
  <string name="gd_swipe_down">مرّر يدك بسرعة للأسفل.</string>
  <string name="gd_swipe_left">مرّر يدك أفقياً لليسار.</string>
  <string name="gd_swipe_right">مرّر يدك أفقياً لليمين.</string>
  <string name="gd_palm">افتح الكف وثبّته نصف ثانية.</string>
  <string name="gd_fist">أغلق القبضة وثبّتها نصف ثانية.</string>
  <string name="gd_thumb_up">ارفع الإبهام مع طي الأصابع.</string>
  <string name="gd_thumb_down">اخفض الإبهام مع طي الأصابع.</string>
  <string name="gd_index">مدّ السبابة فقط لتحريك المؤشر.</string>
  <string name="gd_two">مدّ السبابة والوسطى للتمرير.</string>
  <string name="gd_pinch">قرّب الإبهام من السبابة للنقر.</string>
  <string name="a_next_video">الفيديو التالي</string>
  <string name="a_prev_video">الفيديو السابق</string>
  <string name="a_swipe_left">سحب لليسار</string>
  <string name="a_swipe_right">سحب لليمين</string>
  <string name="a_pause">إيقاف مؤقت</string>
  <string name="a_play">تشغيل</string>
  <string name="a_toggle_play">تبديل التشغيل</string>
  <string name="a_vol_up">رفع الصوت</string>
  <string name="a_vol_down">خفض الصوت</string>
  <string name="a_back">رجوع</string>
  <string name="a_home">الرئيسية</string>
  <string name="a_recents">التطبيقات الأخيرة</string>
  <string name="a_notifs">لوحة الإشعارات</string>
  <string name="a_screenshot">لقطة شاشة</string>
  <string name="a_tap_center">نقر وسط الشاشة</string>
  <string name="a_cursor">تحريك المؤشر</string>
  <string name="a_scroll">تمرير</string>
  <string name="a_click">نقر</string>
  <string name="a_none">لا شيء</string>
</resources>
'''

FILES["app/src/main/res/values-en/strings.xml"] = r'''<?xml version="1.0" encoding="utf-8"?>
<resources>
  <string name="app_name">Abdul3ziz Air Control</string>
  <string name="a11y_desc">Performs the swipe, tap and scroll gestures you choose to control your phone touch-free. It does not read screen content or send any data.</string>
  <string name="tab_home">Home</string>
  <string name="tab_test">Test</string>
  <string name="tab_gestures">Gestures</string>
  <string name="tab_profiles">Profiles</string>
  <string name="tab_settings">Settings</string>
  <string name="subtitle">Control your phone with in-air hand gestures via the front camera — no touch.</string>
  <string name="status">Status</string>
  <string name="running">Running</string>
  <string name="stopped">Stopped</string>
  <string name="paused">Paused</string>
  <string name="a11y_perm">Accessibility</string>
  <string name="camera_perm">Camera</string>
  <string name="notif_perm">Notifications</string>
  <string name="battery_perm">Ignore battery optimization</string>
  <string name="granted">Granted</string>
  <string name="not_granted">Not granted</string>
  <string name="grant">Grant</string>
  <string name="refresh">Refresh</string>
  <string name="cam_state">Camera</string>
  <string name="cam_off">Off</string>
  <string name="cam_idle">Idle</string>
  <string name="cam_active">Active</string>
  <string name="cam_error">Error/Busy</string>
  <string name="hand_state">Hand</string>
  <string name="hand_found">Detected</string>
  <string name="hand_none">None</string>
  <string name="active_profile">Active profile</string>
  <string name="none">None</string>
  <string name="current_app">Current app</string>
  <string name="last_gesture">Last gesture</string>
  <string name="last_action">Last action</string>
  <string name="start">Start air control</string>
  <string name="stop">Stop</string>
  <string name="pause">Pause</string>
  <string name="resume">Resume</string>
  <string name="a11y_needed">Enable accessibility first</string>
  <string name="bubble_hint">Floating button: tap = pause/resume, double-tap = hide, long-press = open app, drag to move.</string>
  <string name="debug_title">Camera &amp; recognition test</string>
  <string name="pose">Pose</string>
  <string name="pinch_dist">Pinch distance</string>
  <string name="hand_size">Hand size</string>
  <string name="record">Record landmarks</string>
  <string name="stop_record">Stop recording</string>
  <string name="record_note">Records hand landmark coordinates only (no images) to a file for tuning. Off by default.</string>
  <string name="guide_title">Gesture guide &amp; mapping</string>
  <string name="guide_sub">Pick a profile, then bind each gesture to an action. Choose None to disable a gesture.</string>
  <string name="profile">Profile</string>
  <string name="log_title">Action log</string>
  <string name="clear">Clear</string>
  <string name="export">Export</string>
  <string name="no_logs">No events yet.</string>
  <string name="profiles_title">App profiles</string>
  <string name="add_profile">Add</string>
  <string name="profiles_sub">The profile switches automatically with the foreground app. General is the fallback.</string>
  <string name="active">Active</string>
  <string name="packages">apps</string>
  <string name="edit_profile">Edit profile</string>
  <string name="profile_name">Profile name</string>
  <string name="select_apps">Select apps</string>
  <string name="media_fallback">Tap screen center if player ignores media key</string>
  <string name="save">Save</string>
  <string name="delete">Delete</string>
  <string name="cancel">Cancel</string>
  <string name="search">Search</string>
  <string name="settings_title">Settings</string>
  <string name="general_sec">General</string>
  <string name="language">Language</string>
  <string name="system">System</string>
  <string name="theme">Theme</string>
  <string name="light">Light</string>
  <string name="dark">Dark</string>
  <string name="only_selected">Camera only runs inside selected apps</string>
  <string name="haptics">Haptic feedback on action</string>
  <string name="performance">Performance</string>
  <string name="active_fps">FPS with hand</string>
  <string name="idle_fps">FPS without hand</string>
  <string name="resolution">Analysis resolution</string>
  <string name="gpu">GPU delegate (experimental)</string>
  <string name="low_light">Low-light mode</string>
  <string name="recognition">Recognition</string>
  <string name="sensitivity">Detection sensitivity</string>
  <string name="swipe_dist">Swipe distance</string>
  <string name="swipe_vel">Swipe velocity</string>
  <string name="hold_ms">Hold duration</string>
  <string name="cooldown_ms">Cooldown between actions</string>
  <string name="pinch_close">Pinch threshold</string>
  <string name="mirror">Direction as I see it (mirror)</string>
  <string name="handedness">Hand to use</string>
  <string name="any_hand">Any hand</string>
  <string name="right_hand">Right</string>
  <string name="left_hand">Left</string>
  <string name="hand_min">Min hand size</string>
  <string name="hand_max">Max hand size</string>
  <string name="cursor_sec">Cursor</string>
  <string name="dead_zone">Dead zone</string>
  <string name="smoothing">Cursor smoothing</string>
  <string name="scroll_step">Scroll step</string>
  <string name="bubble_sec">Floating button</string>
  <string name="bubble_enable">Show floating button</string>
  <string name="bubble_size">Button size</string>
  <string name="bubble_alpha">Button opacity</string>
  <string name="more">More</string>
  <string name="privacy_title">Privacy &amp; permissions</string>
  <string name="privacy_body">All processing is on-device. The app never stores or uploads camera frames, and has no INTERNET permission at all.</string>
  <string name="camera_why">To detect your hand and its landmarks in real time.</string>
  <string name="notif_why">A persistent notification while the camera runs, with an instant stop button.</string>
  <string name="a11y_why">To perform only the swipes, taps, scrolls and global buttons you choose.</string>
  <string name="battery_why">To stop OEM battery managers from killing the background service.</string>
  <string name="privacy_note">The model is bundled in the app. The log is local and exportable. Landmark recording is optional and stores no images.</string>
  <string name="restricted_title">Restricted settings (Android 13+)</string>
  <string name="restricted_body">Because the app is sideloaded, the accessibility toggle may be greyed out. Fix: Settings &gt; Apps &gt; Abdul3ziz Air Control &gt; menu (⋮) &gt; Allow restricted settings, then enable the service.</string>
  <string name="open_settings">Open settings</string>
  <string name="about_title">About</string>
  <string name="about_body">Independent air control using MediaPipe Hand Landmarker and AccessibilityService. No root, fully on-device.</string>
  <string name="license_body">Code: MIT. MediaPipe: Apache-2.0. Hand model: Apache-2.0 (Google). Some architecture patterns inspired by GestureControl (MIT).</string>
  <string name="needs_android11">Requires Android 11+</string>
  <string name="bubble_toggle">Show/hide button</string>
  <string name="notif_stopped">Stopped</string>
  <string name="notif_paused">Paused</string>
  <string name="notif_error">Camera busy/error</string>
  <string name="notif_active">Recognition active</string>
  <string name="notif_idle">Idle — open an enabled app</string>
  <string name="g_swipe_up">Move hand up</string>
  <string name="g_swipe_down">Move hand down</string>
  <string name="g_swipe_left">Move hand left</string>
  <string name="g_swipe_right">Move hand right</string>
  <string name="g_palm">Open palm</string>
  <string name="g_fist">Closed fist</string>
  <string name="g_thumb_up">Thumbs up</string>
  <string name="g_thumb_down">Thumbs down</string>
  <string name="g_index">Index finger point</string>
  <string name="g_two">Two fingers</string>
  <string name="g_pinch">Thumb–index pinch</string>
  <string name="gd_swipe_up">Swipe your hand upward quickly.</string>
  <string name="gd_swipe_down">Swipe your hand downward quickly.</string>
  <string name="gd_swipe_left">Swipe your hand horizontally left.</string>
  <string name="gd_swipe_right">Swipe your hand horizontally right.</string>
  <string name="gd_palm">Open your palm and hold ~0.5s.</string>
  <string name="gd_fist">Close your fist and hold ~0.5s.</string>
  <string name="gd_thumb_up">Raise thumb with other fingers curled.</string>
  <string name="gd_thumb_down">Lower thumb with other fingers curled.</string>
  <string name="gd_index">Extend only the index finger to move the cursor.</string>
  <string name="gd_two">Extend index + middle to scroll.</string>
  <string name="gd_pinch">Bring thumb to index to click.</string>
  <string name="a_next_video">Next video</string>
  <string name="a_prev_video">Previous video</string>
  <string name="a_swipe_left">Swipe left</string>
  <string name="a_swipe_right">Swipe right</string>
  <string name="a_pause">Pause</string>
  <string name="a_play">Play</string>
  <string name="a_toggle_play">Toggle play</string>
  <string name="a_vol_up">Volume up</string>
  <string name="a_vol_down">Volume down</string>
  <string name="a_back">Back</string>
  <string name="a_home">Home</string>
  <string name="a_recents">Recents</string>
  <string name="a_notifs">Notification shade</string>
  <string name="a_screenshot">Screenshot</string>
  <string name="a_tap_center">Tap screen center</string>
  <string name="a_cursor">Move cursor</string>
  <string name="a_scroll">Scroll</string>
  <string name="a_click">Click</string>
  <string name="a_none">None</string>
</resources>
'''
