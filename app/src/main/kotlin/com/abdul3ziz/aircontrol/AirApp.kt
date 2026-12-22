package com.abdul3ziz.aircontrol

import android.app.Application
import android.content.Context
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.Store

class AirApp : Application() {
  override fun onCreate() { super.onCreate()
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { t, e ->
      runCatching { java.io.File(filesDir, "crash.txt").writeText(e.stackTraceToString().take(4000)) }
      previous?.uncaughtException(t, e)
    }
    App.init(this)
  }
}

object App {
  lateinit var ctx: Context
  lateinit var store: Store
  fun init(c: Context) { ctx = c.applicationContext; store = Store(ctx); EventLog.init(ctx) }
}
