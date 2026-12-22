package com.abdul3ziz.aircontrol

import android.app.Application
import android.content.Context
import com.abdul3ziz.aircontrol.data.EventLog
import com.abdul3ziz.aircontrol.data.Store

class AirApp : Application() {
  override fun onCreate() { super.onCreate(); App.init(this) }
}

object App {
  lateinit var ctx: Context
  lateinit var store: Store
  fun init(c: Context) { ctx = c.applicationContext; store = Store(ctx); EventLog.init(ctx) }
}
