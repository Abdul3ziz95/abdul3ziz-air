package com.abdul3ziz.aircontrol.core

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object Loc {
  fun wrap(ctx: Context, lang: String): Context {
    if (lang == "system") return ctx
    val l = Locale(lang)
    val c = Configuration(ctx.resources.configuration)
    c.setLocale(l); c.setLayoutDirection(l)
    return ctx.createConfigurationContext(c)
  }
}
