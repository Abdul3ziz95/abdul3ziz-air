package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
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
    SliderRow(stringResource(R.string.swipe_dist), s.swipeDist, 0.10f..0.35f, 24, { "%.2f".format(it) }) { v -> up { x -> x.copy(swipeDist = v) } }
    SliderRow(stringResource(R.string.swipe_vel), s.swipeVel, 0.3f..1.5f, 23, { "%.1f".format(it) }) { v -> up { x -> x.copy(swipeVel = v) } }
    SliderRow(stringResource(R.string.hold_ms), s.holdMs.toFloat(), 300f..900f, 11, { it.toInt().toString() + "ms" }) { v -> up { x -> x.copy(holdMs = v.toInt()) } }
    SliderRow(stringResource(R.string.cooldown_ms), s.cooldownMs.toFloat(), 300f..1500f, 23, { it.toInt().toString() + "ms" }) { v -> up { x -> x.copy(cooldownMs = v.toInt()) } }
    SliderRow(stringResource(R.string.pinch_close), s.pinchClose, 0.2f..0.4f, 19, { "%.2f".format(it) }) { v -> up { x -> x.copy(pinchClose = v) } }
    SwitchRow(stringResource(R.string.mirror), s.mirror) { up { x -> x.copy(mirror = it) } }
    DropRow(stringResource(R.string.handedness), listOf("any" to stringResource(R.string.any_hand), "right" to stringResource(R.string.right_hand), "left" to stringResource(R.string.left_hand)), s.hand) { up { x -> x.copy(hand = it) } }
    SliderRow(stringResource(R.string.hand_min), s.handMin, 0.04f..0.15f, 10, { "%.2f".format(it) }) { v -> up { x -> x.copy(handMin = v) } }
    SliderRow(stringResource(R.string.hand_max), s.handMax, 0.3f..0.7f, 7, { "%.2f".format(it) }) { v -> up { x -> x.copy(handMax = v) } }
    Section(stringResource(R.string.face_sec))
    SwitchRow(stringResource(R.string.face_enable), s.faceOn) { up { x -> x.copy(faceOn = it) } }
    Section(stringResource(R.string.cursor_sec))
    SwitchRow(stringResource(R.string.cursor_enable), s.cursorOn) { up { x -> x.copy(cursorOn = it) } }
    SliderRow(stringResource(R.string.dead_zone), s.deadZone, 0.002f..0.02f, 17, { "%.3f".format(it) }) { v -> up { x -> x.copy(deadZone = v) } }
    SliderRow(stringResource(R.string.smoothing), s.cursorMc, 0.5f..2f, 14, { "%.1f".format(it) }) { v -> up { x -> x.copy(cursorMc = v) } }
    SliderRow(stringResource(R.string.scroll_step), s.scrollStep, 0.04f..0.12f, 7, { "%.2f".format(it) }) { v -> up { x -> x.copy(scrollStep = v) } }
    Section(stringResource(R.string.bubble_sec))
    SwitchRow(stringResource(R.string.bubble_enable), s.bubbleOn) { Bus.bubbleHidden.value = false; up { x -> x.copy(bubbleOn = it) } }
    SliderRow(stringResource(R.string.bubble_size), s.bubbleSize.toFloat(), 40f..96f, 13, { it.toInt().toString() + "dp" }) { v -> up { x -> x.copy(bubbleSize = v.toInt()) } }
    SliderRow(stringResource(R.string.bubble_alpha), s.bubbleAlpha, 0.3f..1f, 13, { "%.1f".format(it) }) { v -> up { x -> x.copy(bubbleAlpha = v) } }
    Section(stringResource(R.string.more))
    OutlinedButton(onClick = { up { x -> x.copy(tourDone = false) } }, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) { Text(stringResource(R.string.tour_again)) }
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
    PermRow(stringResource(R.string.a11y_perm), stringResource(R.string.a11y_why), a11y) { restricted = true; runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) } }
    PermRow(stringResource(R.string.battery_perm), stringResource(R.string.battery_why), bat) { runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))) } }
    Text(stringResource(R.string.privacy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
  }
  if (restricted) AlertDialog(onDismissRequest = { restricted = false },
    confirmButton = { TextButton(onClick = { restricted = false; runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) } }) { Text(stringResource(R.string.open_settings)) } },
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
    val crash = remember { runCatching { java.io.File(ctx.filesDir, "crash.txt").readText() }.getOrNull() }
    crash?.let { androidx.compose.foundation.text.selection.SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp)) } }
  }
}
