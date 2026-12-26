package com.abdul3ziz.aircontrol.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.layout.size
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
    Section(stringResource(R.string.gestures_sec))
    Text(stringResource(R.string.tuned_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedButton(onClick = { go("gestures") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(stringResource(R.string.customize_btn)) }
    SwitchRow(stringResource(R.string.face_enable), s.faceOn) { up { x -> x.copy(faceOn = it) } }
    Section(stringResource(R.string.hands_sec))
    HandPicker(s.hands) { up { x -> x.copy(hands = it) } }
    DropRow(stringResource(R.string.left_scope), listOf("all" to stringResource(R.string.scope_all), "swipe" to stringResource(R.string.scope_swipe)), s.leftScope) { up { x -> x.copy(leftScope = it) } }
    SwitchRow(stringResource(R.string.swap_hand), s.swapHand) { up { x -> x.copy(swapHand = it) } }
    Text(stringResource(R.string.swap_hand_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Section(stringResource(R.string.cursor_sec))
    SwitchRow(stringResource(R.string.cursor_enable), s.cursorOn) { up { x -> x.copy(cursorOn = it) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
      GestureAnim("CLICK", Modifier.size(84.dp))
      Text(stringResource(R.string.gd_click), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 12.dp))
    }
    Section(stringResource(R.string.bubble_sec))
    SwitchRow(stringResource(R.string.bubble_enable), s.bubbleOn) { Bus.bubbleHidden.value = false; up { x -> x.copy(bubbleOn = it) } }
    if (s.bubbleOn) {
      SliderRow(stringResource(R.string.bubble_size), s.bubbleSize.toFloat(), 40f..96f, 13, { it.toInt().toString() + "dp" }) { v -> up { x -> x.copy(bubbleSize = v.toInt()) } }
      SliderRow(stringResource(R.string.bubble_alpha), s.bubbleAlpha, 0.3f..1f, 13, { "%.1f".format(it) }) { v -> up { x -> x.copy(bubbleAlpha = v) } }
    }
    Section(stringResource(R.string.more))
    OutlinedButton(onClick = { up { x -> x.copy(tourDone = false) } }, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) { Text(stringResource(R.string.tour_again)) }
    OutlinedButton(onClick = { go("privacy") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.privacy_title)) }
    OutlinedButton(onClick = { go("about") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(stringResource(R.string.about_title)) }
    val context = LocalContext.current
    OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(SUPPORT_URL))) } }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(stringResource(R.string.developer_btn)) }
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

private const val SUPPORT_URL = "https://linktr.ee/abdul3ziz95"

@Composable
fun About(go: (String) -> Unit) {
  val ctx = LocalContext.current
  val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
  var support by remember { mutableStateOf(false) }
  val cs = MaterialTheme.colorScheme
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Column(Modifier.fillMaxWidth()
      .background(Brush.verticalGradient(listOf(cs.primary.copy(alpha = 0.20f), cs.secondary.copy(alpha = 0.08f))), RoundedCornerShape(28.dp))
      .padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Image(painterResource(R.drawable.app_logo), null, Modifier.size(112.dp))
      Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 10.dp))
      Text("v" + ver, style = MaterialTheme.typography.labelLarge, color = cs.primary)
      Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
    AboutLine(Icons.Filled.PanTool, stringResource(R.string.about_f1))
    AboutLine(Icons.Filled.TouchApp, stringResource(R.string.about_f2))
    AboutLine(Icons.Filled.Lock, stringResource(R.string.about_f3))
    Button(onClick = { support = true }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp)) {
      Icon(Icons.Filled.Favorite, null)
      Text(stringResource(R.string.support_btn), modifier = Modifier.padding(start = 8.dp))
    }
    OutlinedButton(onClick = { go("licenses") }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(54.dp)) {
      Icon(Icons.Filled.Description, null)
      Text(stringResource(R.string.licenses_btn), modifier = Modifier.padding(start = 8.dp))
    }
    val crash = remember { runCatching { java.io.File(ctx.filesDir, "crash.txt").readText() }.getOrNull() }
    crash?.let { androidx.compose.foundation.text.selection.SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp)) } }
  }
  if (support) AlertDialog(
    onDismissRequest = { support = false },
    icon = { Icon(Icons.Filled.Favorite, null) },
    title = { Text(stringResource(R.string.support_btn)) },
    text = { Text(stringResource(R.string.support_body), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
    confirmButton = {
      Button(onClick = {
        support = false
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(SUPPORT_URL))) }
      }) { Text(stringResource(R.string.follow_us)) }
    },
    dismissButton = { TextButton(onClick = { support = false }) { Text(stringResource(R.string.close)) } })
}

@Composable
private fun AboutLine(icon: ImageVector, text: String) {
  Card(Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(18.dp)) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
      Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 14.dp))
    }
  }
}

@Composable
fun HandPicker(value: String, onPick: (String) -> Unit) {
  DropRow(stringResource(R.string.active_hand), listOf("right" to stringResource(R.string.only_right), "left" to stringResource(R.string.only_left), "both" to stringResource(R.string.both_hands)), value, onPick)
}
