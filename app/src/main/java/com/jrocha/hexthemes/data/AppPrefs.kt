package com.jrocha.hexthemes.data

import android.content.Context

class AppPrefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    var keepAlive: Boolean
        get() = sp.getBoolean("keepAlive", false)
        set(v) = sp.edit().putBoolean("keepAlive", v).apply()
}
