package com.abdul3ziz.aircontrol.ui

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
  // null until the stored settings are read, so the tour never flashes for returning users.
  val saved by App.store.settings.collectAsState(initial = null)
  val st = saved ?: return
  if (!st.tourDone) { Tour(); return }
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
        "about" -> About(go)
        "licenses" -> Licenses { screen = if (back.isEmpty()) "about" else back.removeAt(back.lastIndex) }
      }
    }
  }
}
