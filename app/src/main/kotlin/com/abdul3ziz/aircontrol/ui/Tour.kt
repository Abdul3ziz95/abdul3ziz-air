package com.abdul3ziz.aircontrol.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.scale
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val PRACTICE = listOf(
  "PINCH", "TOUCH_MIDDLE", "TOUCH_RING", "TOUCH_PINKY", "FACE", "SWIPE_UP", "SWIPE_DOWN",
  "FIST", "THUMB_UP", "THUMB_DOWN", "INDEX", "CLICK", "TWO")
private val GOOD = Color(0xFF2E9E57)

/** First-run tour: intro, permissions, live practice of each gesture, customising, buttons. */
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
  val first = 2
  val customize = first + PRACTICE.size
  val buttons = customize + 1
  val last = buttons + 1
  val gesture = PRACTICE.getOrNull(step - first)
  fun finish() {
    Bus.practice.value = false; Bus.practiceCursor.value = false
    act?.stopAir()
    scope.launch { App.store.setSettings(App.store.settings.first().copy(tourDone = true)) }
  }
  BackHandler(step > 0) { step-- }
  DisposableEffect(Unit) { onDispose { Bus.practice.value = false; Bus.practiceCursor.value = false } }
  LaunchedEffect(gesture, cam) {
    Bus.detected.value = null
    Bus.practiceCursor.value = gesture == "INDEX" || gesture == "CLICK"
    Bus.practice.value = gesture != null
    if (gesture != null && cam && !Bus.running.value) act?.startAir()
    if (gesture != null) Bus.paused.value = false
  }
  val cs = MaterialTheme.colorScheme
  Surface(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()
      .background(Brush.verticalGradient(listOf(cs.primary.copy(alpha = 0.20f), Color.Transparent, cs.secondary.copy(alpha = 0.14f))))
      .safeDrawingPadding().padding(20.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          for (i in 0..last) {
            val w by animateDpAsState(if (i == step) 18.dp else 7.dp, label = "dot")
            Box(Modifier.height(7.dp).width(w).background(if (i <= step) cs.primary else cs.primary.copy(alpha = 0.22f), CircleShape))
          }
        }
        TextButton(onClick = { finish() }) { Text(stringResource(R.string.tour_skip)) }
      }
      AnimatedContent(
        targetState = step, modifier = Modifier.weight(1f).fillMaxWidth(), label = "step",
        transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 8 }) togetherWith fadeOut(tween(180)) }
      ) { n ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
          val g = PRACTICE.getOrNull(n - first)
          when {
            n == 0 -> {
              Stage { GestureAnim("SWIPE_LEFT", Modifier.fillMaxSize()) }
              Heading(stringResource(R.string.tour_hello), stringResource(R.string.tour_hello_body))
            }
            n == 1 -> {
              Badge(Icons.Filled.Security)
              Heading(stringResource(R.string.tour_perms), stringResource(R.string.tour_perms_body))
              PermRow(stringResource(R.string.camera_perm), stringResource(R.string.camera_why), cam) { camL.launch(Manifest.permission.CAMERA) }
              PermRow(stringResource(R.string.a11y_perm), stringResource(R.string.a11y_why), a11y) { runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) } }
              HandPicker(s.hands) { scope.launch { App.store.setSettings(s.copy(hands = it)) } }
              if (!a11y) Text(stringResource(R.string.restricted_body), style = MaterialTheme.typography.bodySmall)
              if (android.os.Build.VERSION.SDK_INT >= 33 && !hasNotif(ctx)) TextButton(onClick = { notifL.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.notif_perm)) }
            }
            g != null -> Practice(g, cam) { camL.launch(Manifest.permission.CAMERA) }
            n == customize -> {
              Stage { GestureAnim("TOUCH_RING", Modifier.fillMaxSize()) }
              Heading(stringResource(R.string.tour_custom), stringResource(R.string.tour_custom_body))
            }
            n == buttons -> {
              Badge(Icons.Filled.Tune)
              Heading(stringResource(R.string.tour_buttons), stringResource(R.string.tour_buttons_body))
              SwitchRow(stringResource(R.string.cursor_enable), s.cursorOn) { scope.launch { App.store.setSettings(s.copy(cursorOn = it)) } }
              SwitchRow(stringResource(R.string.bubble_enable), s.bubbleOn) { scope.launch { App.store.setSettings(s.copy(bubbleOn = it)) } }
              SwitchRow(stringResource(R.string.face_enable), s.faceOn) { scope.launch { App.store.setSettings(s.copy(faceOn = it)) } }
            }
            else -> {
              Badge(Icons.Filled.CheckCircle)
              Heading(stringResource(R.string.tour_ready), stringResource(R.string.tour_ready_body))
              if (!a11y) OutlinedButton(onClick = { step = 1 }) { Text(stringResource(R.string.a11y_needed)) }
            }
          }
        }
      }
      Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (step > 0) OutlinedButton(onClick = { step-- }, shape = RoundedCornerShape(18.dp), modifier = Modifier.height(54.dp)) { Text(stringResource(R.string.tour_back)) }
        else Spacer(Modifier.width(1.dp))
        Button(onClick = { if (step < last) step++ else finish() }, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).height(54.dp)) {
          Text(stringResource(if (step < last) R.string.tour_next else R.string.tour_finish))
        }
      }
    }
  }
}

@Composable
private fun Practice(key: String, cam: Boolean, askCam: () -> Unit) {
  val detected by Bus.detected.collectAsState()
  val hand by Bus.hand.collectAsState()
  val other by Bus.otherHand.collectAsState()
  // Stays green once recognised, even while later events keep arriving.
  var ok by remember(key) { mutableStateOf(false) }
  LaunchedEffect(detected) { if (detected == key) ok = true }
  val name = key.lowercase()
  val ring by animateColorAsState(if (ok) GOOD else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), label = "ring")
  val pop by animateFloatAsState(if (ok) 1.06f else 1f, spring(dampingRatio = Spring.DampingRatioHighBouncy), label = "pop")
  Box(Modifier.size(230.dp).scale(pop)
    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(40.dp))
    .border(3.dp, ring, RoundedCornerShape(40.dp)).padding(18.dp)) {
    GestureAnim(key, Modifier.fillMaxSize())
    if (ok) Icon(Icons.Filled.CheckCircle, null, tint = GOOD, modifier = Modifier.size(40.dp).align(Alignment.TopEnd))
  }
  Heading(locKey("g_" + name), locKey("gd_" + name))
  val s by App.store.settings.collectAsState(initial = Settings())
  val scope = rememberCoroutineScope()
  // Swipes need the left hand switched on.
  if (key.startsWith("SWIPE") && s.hands == "right") HandPicker(s.hands) { scope.launch { App.store.setSettings(s.copy(hands = it)) } }
  if (key.startsWith("SWIPE")) Text(stringResource(R.string.swipes_are_left), color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.Center)
  Text(stringResource(R.string.tour_does) + " " + locKey("tour_" + name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
  Text(
    stringResource(when { !cam -> R.string.tour_need_cam; ok -> R.string.tour_done_ok; key == "FACE" -> R.string.tour_try_face; other -> R.string.wrong_hand; hand -> R.string.tour_try; else -> R.string.tour_show_hand }),
    color = if (ok) GOOD else MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp))
  if (!cam) Button(onClick = askCam) { Text(stringResource(R.string.grant)) }
}

@Composable
private fun Stage(content: @Composable () -> Unit) {
  Box(Modifier.size(230.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(40.dp)).padding(18.dp)) { content() }
}

@Composable
private fun Badge(icon: ImageVector) {
  Box(Modifier.size(112.dp).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)), CircleShape), contentAlignment = Alignment.Center) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(58.dp))
  }
}

@Composable
private fun Heading(title: String, body: String) {
  Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
  Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
}
