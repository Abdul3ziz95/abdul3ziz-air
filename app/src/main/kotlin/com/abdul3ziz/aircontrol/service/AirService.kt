package com.abdul3ziz.aircontrol.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.abdul3ziz.aircontrol.App
import com.abdul3ziz.aircontrol.MainActivity
import com.abdul3ziz.aircontrol.R
import com.abdul3ziz.aircontrol.a11y.AirAccessibility
import com.abdul3ziz.aircontrol.camera.CamController
import com.abdul3ziz.aircontrol.camera.FaceEngine
import com.abdul3ziz.aircontrol.camera.HandEngine
import com.abdul3ziz.aircontrol.gestures.MouthTrigger
import com.abdul3ziz.aircontrol.core.Bus
import com.abdul3ziz.aircontrol.core.Loc
import com.abdul3ziz.aircontrol.data.ActionId
import com.abdul3ziz.aircontrol.data.Defaults
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.GestureId
import com.abdul3ziz.aircontrol.data.mapKey
import com.abdul3ziz.aircontrol.data.Profile
import com.abdul3ziz.aircontrol.data.Recorder
import com.abdul3ziz.aircontrol.data.Settings
import com.abdul3ziz.aircontrol.gestures.Dir
import com.abdul3ziz.aircontrol.gestures.Ev
import com.abdul3ziz.aircontrol.gestures.GestureConfig
import com.abdul3ziz.aircontrol.gestures.GestureEngine
import com.abdul3ziz.aircontrol.gestures.HandGate
import com.abdul3ziz.aircontrol.gestures.HandFrame
import com.abdul3ziz.aircontrol.gestures.HandMath
import com.abdul3ziz.aircontrol.gestures.Pose
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AirService : Service() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var jobs = listOf<Job>()
  private val handler = Handler(Looper.getMainLooper())
  private var cam: CamController? = null
  private var hand: HandEngine? = null
  private var face: FaceEngine? = null
  private var mouth = MouthTrigger()
  private var engine: GestureEngine? = null
  private var gate = HandGate()
  private var curLeft = false
  private var cfgNow = Settings()
  private var profiles = listOf<Profile>()
  private var cameraOn = false
  private var screenOn = true
  private var camKey = ""
  private var lctx: Context = this
  private var fpsCount = 0
  private var fpsT = 0L
  private var lastNotif = ""
  override fun onBind(intent: Intent?): IBinder? = null
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      "STOP" -> { stopAll(); return START_NOT_STICKY }
      "PAUSE" -> { Bus.togglePause(); updateNotif(); return START_NOT_STICKY }
      "BUBBLE" -> { Bus.bubbleHidden.value = !Bus.bubbleHidden.value; return START_NOT_STICKY }
      else -> if (!Bus.running.value) startAll()
    }
    return START_NOT_STICKY
  }
  private fun startAll() {
    Bus.running.value = true; Bus.paused.value = false
    lctx = Loc.wrap(this, cfgNow.lang)
    val ch = NotificationChannel("air", lctx.getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW)
    (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    try {
      ServiceCompat.startForeground(this, 1, buildNotif(), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0)
    } catch (e: Exception) { Bus.running.value = false; stopSelf(); return }
    val f = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }
    registerReceiver(screenRx, f)
    jobs = listOf(
      scope.launch { App.store.settings.collect { onSettings(it) } },
      scope.launch { App.store.profiles.collect { profiles = it; maybeCamera() } },
      scope.launch { Bus.paused.collect { maybeCamera(); updateNotif() } },
      scope.launch { Bus.activePkg.collect { maybeCamera(); updateNotif() } },
      scope.launch { Bus.debugOpen.collect { maybeCamera() } },
      scope.launch { Bus.practice.collect { maybeCamera(); newEngine(cfgNow) } },
      scope.launch { Bus.practiceCursor.collect { newEngine(cfgNow) } },
      scope.launch { armTimer(App.store.settings.first().sessionMin) },
      scope.launch { Bus.previewProvider.collect { cam?.setPreview(it) } }
    )
    maybeCamera()
  }
  private fun onSettings(s: Settings) {
    val prev = cfgNow; cfgNow = s
    lctx = Loc.wrap(this, s.lang)
    // Only a change that matters to recognition restarts it; moving the bubble must not.
    if (engine?.cfg != cfgFrom(s)) newEngine(s)
    if (cameraOn && camKey(s) != camKey) { stopCamera(); startCamera() }
    if (prev.lang != s.lang) updateNotif()
    maybeCamera()
  }
  private fun cfgFrom(s: Settings): GestureConfig {
    val swipeOnly = !Bus.practice.value && curLeft && s.leftScope == "swipe"
    return GestureConfig(
      pointer = if (Bus.practice.value) Bus.practiceCursor.value else s.cursorOn && !swipeOnly,
      extras = !swipeOnly)
  }
  private fun newEngine(s: Settings) {
    engine = GestureEngine(cfgFrom(s))
    // The old engine can no longer take its cursor down, so do it here.
    Bus.cursor.value = null; Bus.holdProgress.value = 0f
  }
  private fun camKey(s: Settings) = "${s.faceOn}|${Bus.debugOpen.value}"
  private var endElapsed = 0L
  private val timerCheck = object : Runnable {
    override fun run() {
      if (endElapsed == 0L || !Bus.running.value) return
      if (SystemClock.elapsedRealtime() >= endElapsed) stopAll() else handler.postDelayed(this, 5000)
    }
  }
  private fun armTimer(minutes: Int) {
    handler.removeCallbacks(timerCheck)
    endElapsed = if (minutes > 0) SystemClock.elapsedRealtime() + minutes * 60000L else 0L
    Bus.sessionEnd.value = if (minutes > 0) System.currentTimeMillis() + minutes * 60000L else 0L
    if (minutes > 0) handler.postDelayed(timerCheck, 5000)
    lastNotif = ""; updateNotif()
  }
  private fun activeProfile(): Profile? {
    val pkg = Bus.activePkg.value
    val p = profiles.firstOrNull { it.enabled && it.packages.contains(pkg) }
    Bus.activeProfile.value = p?.name ?: ""
    return p ?: profiles.firstOrNull { it.id == "general" }
  }
  private fun maybeCamera() {
    val want = Bus.running.value && !Bus.paused.value && screenOn && (Bus.debugOpen.value || Bus.practice.value || activeProfile() != null)
    val key = camKey(cfgNow)
    if (want) handler.removeCallbacks(lateStop)
    if (want && !cameraOn) startCamera()
    else if (!want && cameraOn) {
      // Pause and screen-off stop at once; an app switch gets a grace period.
      if (Bus.paused.value || !screenOn || !Bus.running.value) stopCamera()
      else { handler.removeCallbacks(lateStop); handler.postDelayed(lateStop, 1500) }
    }
    else if (want && cameraOn && key != camKey) { stopCamera(); startCamera() }
    Bus.camState.value = when { !Bus.running.value -> "off"; cameraOn -> "active"; else -> "idle" }
    updateNotif()
  }
  private val lateStop = Runnable {
    if (cameraOn && !Bus.debugOpen.value && !Bus.practice.value && activeProfile() == null) { stopCamera(); Bus.camState.value = "idle"; updateNotif() }
  }
  private fun startCamera() {
    val s = cfgNow
    newEngine(s)
    gate = HandGate()
    hand = HandEngine(this, { msg -> handler.post { Bus.lastAction.value = msg; EventLog.add("NONE", "NONE", "model: " + msg) } }) { f -> handler.post { process(f) } }
    mouth = MouthTrigger()
    if (s.faceOn) {
      face = FaceEngine(this) { open -> handler.post { if (cameraOn && mouth.update(SystemClock.uptimeMillis(), open)) onGesture(GestureId.FACE) } }
      face?.initError?.let { Bus.lastAction.value = it; EventLog.add("NONE", "NONE", "model: " + it) }
    }
    cam = CamController(this).apply {
      onFrame = { bmp, ts -> hand?.send(bmp, ts); face?.send(bmp, ts); tickFps() }
      onError = { msg -> Bus.camState.value = "error"; Bus.lastAction.value = msg; handler.postDelayed({ if (cameraOn && Bus.camState.value == "error") { stopCamera(); startCamera() } }, 4000) }
      minGapMs = 20
      start(640, 480, false, Bus.debugOpen.value)
    }
    cam?.setPreview(Bus.previewProvider.value)
    cameraOn = true; camKey = camKey(s)
  }
  private fun stopCamera() {
    cam?.stop(); hand?.close(); face?.close(); cam = null; hand = null; face = null; cameraOn = false
    Bus.hand.value = false; Bus.otherHand.value = false; Bus.handLeft.value = null; Bus.holdProgress.value = 0f; Bus.frame.value = null; Bus.cursor.value = null; Bus.fps.value = 0
  }
  private fun tickFps() {
    fpsCount++
    val now = SystemClock.uptimeMillis()
    if (fpsT == 0L) fpsT = now
    if (now - fpsT >= 1000) { Bus.fps.value = fpsCount; fpsCount = 0; fpsT = now }
  }
  private fun process(f: HandFrame?) {
    // A result still on its way after the camera stopped must not bring the cursor back.
    if (!cameraOn) return
    val s = cfgNow
    val t = SystemClock.uptimeMillis()
    val left = f != null && gate.isLeft(t, f.right != s.swapHand, f.score)
    val allowed = f != null && when (s.hands) { "left" -> left; "both" -> true; else -> !left }
    // Each hand has its own actions and scope: start clean when the other one takes over.
    if (allowed && left != curLeft) { curLeft = left; newEngine(s) }
    val ff = if (allowed) f else null
    Bus.otherHand.value = f != null && !allowed
    Bus.handLeft.value = if (f == null) null else left
    val evs = engine?.update(t, ff) ?: emptyList()
    Bus.hand.value = ff != null
    Bus.frame.value = ff
    Bus.pose.value = engine?.lastPose?.name ?: ""
    Bus.holdProgress.value = engine?.holdProgress ?: 0f
    if (!s.cursorOn || Bus.practice.value) Bus.cursor.value = null
    if (ff != null) {
      Bus.pinch.value = HandMath.pinchDist(ff); Bus.handSize.value = HandMath.size(ff)
      if (Recorder.recording.value) Recorder.write(ff)
    }
    cam?.minGapMs = 1000L / (engine?.fpsNow ?: 30) - 13
    for (ev in evs) dispatch(ev)
  }
  private fun act(prof: Profile, g: GestureId): ActionId =
    runCatching { ActionId.valueOf(prof.map[mapKey(g, curLeft)] ?: Defaults.map[g.name] ?: "NONE") }.getOrDefault(ActionId.NONE)
  /** A recognised gesture: reported to the tour while practising, executed otherwise. */
  private fun onGesture(g: GestureId) {
    if (Bus.paused.value) return
    if (Bus.practice.value) {
      Bus.detected.value = g.name
      if (cfgNow.haptics) AirAccessibility.instance?.haptic()
      return
    }
    val prof = activeProfile() ?: return
    runAct(act(prof, g), g, prof)
  }
  private fun dispatch(ev: Ev) {
    when (ev) {
      is Ev.Swipe -> onGesture(when (ev.d) { Dir.UP -> GestureId.SWIPE_UP; Dir.DOWN -> GestureId.SWIPE_DOWN; Dir.LEFT -> GestureId.SWIPE_LEFT; Dir.RIGHT -> GestureId.SWIPE_RIGHT })
      is Ev.Hold -> onGesture(when (ev.p) { Pose.FIST -> GestureId.FIST; Pose.THUMB_UP -> GestureId.THUMB_UP; Pose.THUMB_DOWN -> GestureId.THUMB_DOWN; else -> return })
      is Ev.Touch -> onGesture(when (ev.p) { Pose.PINCH -> GestureId.PINCH; Pose.PINCH_MIDDLE -> GestureId.TOUCH_MIDDLE; Pose.PINCH_RING -> GestureId.TOUCH_RING; Pose.PINCH_PINKY -> GestureId.TOUCH_PINKY; else -> return })
      else -> {
        if (ev == Ev.Lost || ev == Ev.PointerEnd) { Bus.cursor.value = null; return }
        if (Bus.practice.value) {
          val name = when (ev) { is Ev.Pointer -> "INDEX"; is Ev.Click -> "CLICK"; is Ev.Scroll -> "TWO"; else -> return }
          // Keep a click on screen while the pointer keeps reporting.
          if (name != "INDEX" || Bus.detected.value != "CLICK") Bus.detected.value = name
          return
        }
        val prof = activeProfile() ?: return
        when (ev) {
          is Ev.Pointer -> if (act(prof, GestureId.INDEX) == ActionId.CURSOR) Bus.cursor.value = Triple(ev.x, ev.y, true)
          is Ev.Click -> if (act(prof, GestureId.INDEX) == ActionId.CURSOR) {
            Exec.tap(ev.x, ev.y); Bus.clickFlash.value = SystemClock.uptimeMillis(); log(GestureId.PINCH, ActionId.CLICK)
          }
          is Ev.Scroll -> if (act(prof, GestureId.TWO) == ActionId.SCROLL) { Exec.scroll(ev.dy); log(GestureId.TWO, ActionId.SCROLL) }
          else -> {}
        }
      }
    }
  }
  private fun runAct(a: ActionId, g: GestureId, prof: Profile) {
    when (a) {
      ActionId.NEXT_VIDEO -> Exec.swipe(Dir.UP)
      ActionId.PREV_VIDEO -> Exec.swipe(Dir.DOWN)
      ActionId.SWIPE_LEFT -> Exec.swipe(Dir.LEFT)
      ActionId.SWIPE_RIGHT -> Exec.swipe(Dir.RIGHT)
      ActionId.PAUSE -> Exec.media(false, prof.mediaTapFallback)
      ActionId.PLAY -> Exec.media(true, prof.mediaTapFallback)
      ActionId.TOGGLE_PLAY -> Exec.media(null, prof.mediaTapFallback)
      ActionId.VOL_UP -> Exec.volume(true)
      ActionId.VOL_DOWN -> Exec.volume(false)
      ActionId.BACK, ActionId.HOME, ActionId.RECENTS, ActionId.NOTIFS, ActionId.SCREENSHOT -> Exec.global(a)
      ActionId.TAP_CENTER -> Exec.tapCenter()
      ActionId.LIKE -> Exec.like()
      else -> {}
    }
    if (a != ActionId.NONE) {
      log(g, a); Bus.lastGesture.value = g.name; Bus.lastAction.value = a.name
      if (cfgNow.haptics) AirAccessibility.instance?.haptic()
    }
  }
  private fun log(g: GestureId, a: ActionId) { EventLog.add(g.name, a.name, Bus.activePkg.value) }
  private val screenRx = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      when (intent?.action) {
        Intent.ACTION_SCREEN_OFF -> { screenOn = false; if (cameraOn) stopCamera(); updateNotif() }
        Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> { screenOn = true; maybeCamera(); if (endElapsed > 0L) handler.post(timerCheck) }
      }
    }
  }
  private fun notifText(): String {
    val s = when { !Bus.running.value -> R.string.notif_stopped; Bus.paused.value -> R.string.notif_paused; Bus.camState.value == "error" -> R.string.notif_error; cameraOn -> R.string.notif_active; else -> R.string.notif_idle }
    val prof = Bus.activeProfile.value
    return lctx.getString(s) + if (prof.isNotEmpty()) " · " + prof else ""
  }
  private fun buildNotif(): android.app.Notification {
    val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun act(code: Int, action: String, title: String, icon: Int) =
      NotificationCompat.Action(icon, title, PendingIntent.getService(this, code, Intent(this, AirService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    return NotificationCompat.Builder(this, "air")
      .setSmallIcon(R.drawable.ic_stat)
      .setContentTitle(lctx.getString(R.string.app_name))
      .setContentText(notifText())
      .setContentIntent(pi)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .apply { val end = Bus.sessionEnd.value; if (end > 0L) { setWhen(end); setUsesChronometer(true); setChronometerCountDown(true) } }
      .addAction(act(1, "STOP", lctx.getString(R.string.stop), android.R.drawable.ic_menu_close_clear_cancel))
      .addAction(act(2, "PAUSE", lctx.getString(if (Bus.paused.value) R.string.resume else R.string.pause), android.R.drawable.ic_media_pause))
      .addAction(act(3, "BUBBLE", lctx.getString(R.string.bubble_toggle), android.R.drawable.ic_menu_view))
      .build()
  }
  private fun updateNotif() {
    if (!Bus.running.value) return
    val txt = notifText()
    if (txt == lastNotif) return
    lastNotif = txt
    runCatching { NotificationManagerCompat.from(this).notify(1, buildNotif()) }
  }
  private fun stopAll() {
    jobs.forEach { it.cancel() }; jobs = listOf()
    handler.removeCallbacksAndMessages(null)
    stopCamera()
    runCatching { unregisterReceiver(screenRx) }
    Recorder.stop()
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    Bus.running.value = false; Bus.paused.value = false; Bus.camState.value = "off"; Bus.cursor.value = null
    lastNotif = ""; endElapsed = 0L; Bus.sessionEnd.value = 0L
    stopSelf()
  }
  override fun onDestroy() { if (Bus.running.value) stopAll(); super.onDestroy() }
}
