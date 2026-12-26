package com.abdul3ziz.aircontrol.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.abdul3ziz.aircontrol.R

/** [files] are original license texts under assets/licenses. */
private class Lib(
  val name: String, val owner: String?, val type: String, val files: List<String>,
  val parts: String? = null, val copyright: String? = null, val url: String? = null, val note: Int? = null)

private const val APACHE = "apache-2.0.txt"

// Taken from the resolved release dependencies and their published POM files (v1.6.0).
private val LIBS = listOf(
  Lib("GestureControl (Abdul3ziz Air Control)", "Abdul3ziz95", "MIT", listOf("mit-app.txt"),
    copyright = "Copyright (c) 2026 Abdul3ziz95", url = "https://github.com/Abdul3ziz95/abdul3ziz-air", note = R.string.lic_note_app),
  Lib("MediaPipe Tasks", "The MediaPipe Authors", "Apache 2.0", listOf(APACHE),
    parts = "tasks-vision 0.10.20\ntasks-core 0.10.20", url = "https://github.com/google-ai-edge/mediapipe", note = R.string.lic_note_mp),
  Lib("MediaPipe Hand & Face Landmarker models", "Google", "Apache 2.0", listOf(APACHE),
    parts = "hand_landmarker.task (float16/1)\nface_landmarker.task (float16/1)", url = "https://ai.google.dev/edge/mediapipe/solutions/vision/hand_landmarker"),
  Lib("GestureControl — architecture patterns", null, "MIT", listOf("mit-gesturecontrol.txt"), note = R.string.lic_note_gc),
  Lib("AndroidX & Jetpack Compose", "The Android Open Source Project", "Apache 2.0", listOf(APACHE),
    parts = "Compose 1.8.1, Material3 1.3.2, Material Icons 1.7.8\nCameraX 1.4.1, DataStore 1.1.3, Lifecycle 2.9.0\nActivity 1.10.1, Core 1.16.0, AppCompat 1.7.0\n+ their AndroidX dependencies",
    url = "https://github.com/androidx/androidx"),
  Lib("libyuv (in CameraX camera-core)", "The LibYuv Project Authors", "BSD", listOf("bsd-libyuv.txt"),
    copyright = "Copyright 2011 The LibYuv Project Authors", url = "https://chromium.googlesource.com/libyuv/libyuv/"),
  Lib("Protocol Buffers", "Google Inc.", "BSD-3-Clause", listOf("bsd-protobuf.txt"),
    parts = "protobuf-javalite 4.26.1\ndatastore-preferences-external-protobuf 1.1.3",
    copyright = "Copyright 2008 Google Inc.", url = "https://github.com/protocolbuffers/protobuf"),
  Lib("Kotlin & kotlinx", "JetBrains", "Apache 2.0", listOf(APACHE),
    parts = "kotlin-stdlib 2.1.21 (jdk7/jdk8 1.8.0)\nparcelize / android-extensions runtime 1.9.22\ncoroutines 1.10.1, serialization 1.8.1\nannotations 23.0.0",
    url = "https://github.com/JetBrains/kotlin"),
  Lib("Guava", "Google / Guava authors", "Apache 2.0", listOf(APACHE),
    parts = "guava 33.4.0-android\nfailureaccess 1.0.2\nlistenablefuture 9999.0", url = "https://github.com/google/guava"),
  Lib("Okio", "Square, Inc.", "Apache 2.0", listOf(APACHE), parts = "okio 3.4.0", url = "https://github.com/square/okio"),
  Lib("Google support libraries", "Google and the respective authors", "Apache 2.0", listOf(APACHE),
    parts = "flogger 0.6, auto-value 1.8.1\nerror_prone_annotations 2.36.0\nj2objc-annotations 3.0.0, jsr305 3.0.2\ndatatransport 3.0.0 / 3.1.0\nfirebase-encoders 16.0.0 – 18.0.0"),
  Lib("Dagger (in datatransport)", "The Dagger Authors", "Apache 2.0", listOf(APACHE), url = "https://github.com/google/dagger"),
  Lib("javax.inject & JSpecify", "The respective authors", "Apache 2.0", listOf(APACHE),
    parts = "javax.inject 1\njspecify 1.0.0"),
  Lib("Checker Framework annotations", "Checker Framework developers", "MIT", listOf("mit-checker.txt"),
    parts = "checker-qual 3.43.0\nchecker-compat-qual 2.5.3", copyright = "Copyright 2004-present by the Checker Framework developers",
    url = "https://checkerframework.org", note = R.string.lic_note_checker),
)

@Composable
fun Licenses(onBack: () -> Unit) {
  var open by rememberSaveable { mutableStateOf<String?>(null) }
  Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
      Text(stringResource(R.string.licenses_btn), style = MaterialTheme.typography.titleLarge)
    }
    LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
      item { Text(stringResource(R.string.licenses_intro), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp)) }
      items(LIBS, key = { it.name }) { lib -> LibCard(lib, open == lib.name) { open = if (open == lib.name) null else lib.name } }
    }
  }
}

@Composable
private fun LibCard(lib: Lib, expanded: Boolean, toggle: () -> Unit) {
  val ctx = LocalContext.current
  val cs = MaterialTheme.colorScheme
  Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(18.dp)) {
    Row(Modifier.fillMaxWidth().clickable(onClick = toggle).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(lib.name, style = MaterialTheme.typography.titleSmall)
        Text(lib.type, style = MaterialTheme.typography.labelMedium, color = cs.primary)
      }
      Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
    }
    if (expanded) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
      lib.owner?.let { Field(R.string.lic_owner, it) }
      Field(R.string.lic_type, lib.type)
      lib.parts?.let { Field(R.string.lic_parts, it) }
      lib.copyright?.let { Field(R.string.lic_copyright, it) }
      lib.note?.let { Field(R.string.lic_note, stringResource(it)) }
      lib.url?.let { url ->
        TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
          Text(stringResource(R.string.lic_source) + ": " + url)
        }
      }
      HorizontalDivider(Modifier.padding(vertical = 8.dp))
      Text(stringResource(R.string.lic_text), style = MaterialTheme.typography.titleSmall)
      val text = remember(lib.name) {
        lib.files.joinToString("\n\n") { f -> runCatching { ctx.assets.open("licenses/$f").bufferedReader().use { it.readText() } }.getOrDefault(f) }
      }
      // License texts are English and keep their original left-to-right layout.
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(text, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr), modifier = Modifier.padding(top = 6.dp))
      }
    }
  }
}

@Composable
private fun Field(label: Int, value: String) {
  Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
  Text(value, style = MaterialTheme.typography.bodyMedium)
}
