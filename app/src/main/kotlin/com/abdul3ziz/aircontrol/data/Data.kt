package com.abdul3ziz.aircontrol.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.abdul3ziz.aircontrol.gestures.HandFrame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

enum class GestureId { FACE, PINCH, TOUCH_MIDDLE, TOUCH_RING, TOUCH_PINKY, SWIPE_UP, SWIPE_DOWN, SWIPE_LEFT, SWIPE_RIGHT, FIST, THUMB_UP, THUMB_DOWN, INDEX, TWO }
enum class ActionId { NEXT_VIDEO, PREV_VIDEO, SWIPE_LEFT, SWIPE_RIGHT, PAUSE, PLAY, TOGGLE_PLAY, VOL_UP, VOL_DOWN, BACK, HOME, RECENTS, NOTIFS, SCREENSHOT, TAP_CENTER, CURSOR, SCROLL, CLICK, LIKE, NONE }

/** Each hand has its own actions; the right hand keeps the plain name. The face is not a hand. */
fun mapKey(g: GestureId, left: Boolean) = if (left && g != GestureId.FACE) "L:" + g.name else g.name

@Serializable
data class Profile(val id: String, val name: String, val packages: List<String> = emptyList(), val map: Map<String, String> = emptyMap(), val enabled: Boolean = true, val mediaTapFallback: Boolean = true)

object Defaults {
  val map = mapOf(
    "FACE" to "NEXT_VIDEO", "TOUCH_MIDDLE" to "PREV_VIDEO", "TOUCH_RING" to "LIKE", "TOUCH_PINKY" to "TOGGLE_PLAY",
    "SWIPE_UP" to "NEXT_VIDEO", "SWIPE_DOWN" to "PREV_VIDEO", "SWIPE_LEFT" to "SWIPE_LEFT", "SWIPE_RIGHT" to "SWIPE_RIGHT",
    "FIST" to "SCREENSHOT", "THUMB_UP" to "VOL_UP", "THUMB_DOWN" to "VOL_DOWN",
    "INDEX" to "CURSOR", "TWO" to "SCROLL", "PINCH" to "NEXT_VIDEO")
  fun profiles() = listOf(
    Profile("tiktok", "TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), map),
    Profile("instagram", "Instagram", listOf("com.instagram.android"), map),
    Profile("youtube", "YouTube", listOf("com.google.android.youtube"), map, mediaTapFallback = false),
    Profile("snapchat", "Snapchat", listOf("com.snapchat.android"), map),
    Profile("facebook", "Facebook", listOf("com.facebook.katana"), map),
    Profile("browser", "Browser", listOf("com.android.chrome", "org.mozilla.firefox", "com.opera.browser", "com.brave.browser", "com.microsoft.emmx", "com.sec.android.app.sbrowser"), map),
    Profile("gallery", "Gallery", listOf("com.hihonor.gallery", "com.sec.android.gallery3d", "com.miui.gallery", "com.coloros.gallery3d", "com.google.android.apps.photos"), map),
    Profile("general", "General", emptyList(), map, mediaTapFallback = false))
}

@Serializable
data class Settings(
  val lang: String = "ar", val theme: String = "system", val onlySelected: Boolean = false,
  val activeFps: Int = 24, val idleFps: Int = 8, val resW: Int = 640, val resH: Int = 480,
  val gpu: Boolean = false, val sensitivity: Float = 0.5f,
  val swipeDist: Float = 0.16f, val swipeVel: Float = 0.55f, val holdMs: Int = 500, val cooldownMs: Int = 700,
  val pinchClose: Float = 0.30f, val mirror: Boolean = true, val hand: String = "any",
  val handMin: Float = 0.06f, val handMax: Float = 0.60f, val lowLight: Boolean = false,
  val bubbleOn: Boolean = false, val cursorOn: Boolean = false, val faceOn: Boolean = true, val tourDone: Boolean = false, val sessionMin: Int = 0, /** "right", "left" or "both". */
  val hands: String = "right",
  /** What the left hand does: "all" gestures or "swipe" only. */
  val leftScope: String = "all", val swapHand: Boolean = false, val bubbleSize: Int = 64, val bubbleAlpha: Float = 0.9f, val bubbleX: Int = 20, val bubbleY: Int = 300,
  val deadZone: Float = 0.006f, val cursorMc: Float = 1.2f, val scrollStep: Float = 0.07f, val haptics: Boolean = true)

class Store(ctx: Context) {
  private val ds = PreferenceDataStoreFactory.create { ctx.preferencesDataStoreFile("air") }
  val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val kS = stringPreferencesKey("settings")
  private val kP = stringPreferencesKey("profiles")
  val settings: Flow<Settings> = ds.data.map { p -> p[kS]?.let { json.decodeFromString(Settings.serializer(), it) } ?: Settings() }
  val profiles: Flow<List<Profile>> = ds.data.map { p -> p[kP]?.let { json.decodeFromString(ListSerializer(Profile.serializer()), it) } ?: Defaults.profiles() }
  suspend fun setSettings(s: Settings) { ds.edit { it[kS] = json.encodeToString(Settings.serializer(), s) } }
  suspend fun setProfiles(l: List<Profile>) { ds.edit { it[kP] = json.encodeToString(ListSerializer(Profile.serializer()), l) } }
}

@Serializable
data class LogEntry(val t: Long, val gesture: String, val action: String, val pkg: String)

object EventLog {
  private const val KEEP_MS = 5 * 60_000L
  private lateinit var file: File
  private val json = Json { ignoreUnknownKeys = true }
  val entries = MutableStateFlow<List<LogEntry>>(emptyList())
  /** All log work happens here, so writing the file never delays a gesture. */
  private val io = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
  fun init(ctx: Context) {
    file = File(ctx.filesDir, "events.jsonl")
    io.execute {
      runCatching { if (file.exists()) entries.value = file.readLines().mapNotNull { runCatching { json.decodeFromString(LogEntry.serializer(), it) }.getOrNull() }.takeLast(200) }
      expire()
    }
    io.scheduleWithFixedDelay({ expire() }, 10, 10, java.util.concurrent.TimeUnit.SECONDS)
  }
  /** The whole log is erased five minutes after its oldest line. */
  private fun expire() {
    val first = entries.value.firstOrNull() ?: return
    if (System.currentTimeMillis() - first.t >= KEEP_MS) erase()
  }
  private fun erase() { entries.value = emptyList(); runCatching { file.delete() } }
  fun add(gesture: String, action: String, pkg: String) {
    val e = LogEntry(System.currentTimeMillis(), gesture, action, pkg)
    io.execute {
      expire()
      val l = (entries.value + e).takeLast(200)
      entries.value = l
      runCatching { file.writeText(l.joinToString("\n") { json.encodeToString(LogEntry.serializer(), it) }) }
    }
  }
  fun clear() { io.execute { erase() } }
  fun export(): String = entries.value.joinToString("\n") { json.encodeToString(LogEntry.serializer(), it) }
}

object Recorder {
  val recording = MutableStateFlow(false)
  var lastFile: String? = null; private set
  private var writer: java.io.BufferedWriter? = null
  fun start(ctx: Context) {
    val dir = ctx.getExternalFilesDir("recordings") ?: ctx.filesDir
    dir.mkdirs()
    val f = File(dir, "hand-" + System.currentTimeMillis() + ".jsonl")
    writer = f.bufferedWriter(); lastFile = f.absolutePath; recording.value = true
  }
  fun write(f: HandFrame) {
    if (!recording.value) return
    val pts = f.lm.joinToString(",") { "[" + it.x + "," + it.y + "]" }
    runCatching { writer?.write("{\"t\":" + f.t + ",\"right\":" + f.right + ",\"lm\":[" + pts + "]}\n") }
  }
  fun stop() { recording.value = false; runCatching { writer?.flush(); writer?.close() }; writer = null }
}
