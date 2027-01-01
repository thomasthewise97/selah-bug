package com.selahbug.phone

import android.content.Context
import android.content.res.Configuration

object ThemePreference {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
    private const val PREFS = "selah_bug"
    private const val KEY = "themePref"

    fun load(context: Context): String {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, SYSTEM)
            ?: SYSTEM
        return if (raw == LIGHT || raw == DARK) raw else SYSTEM
    }

    fun save(context: Context, pref: String) {
        val value = if (pref == LIGHT || pref == DARK) pref else SYSTEM
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, value)
            .apply()
    }

    fun isDark(context: Context, pref: String = load(context)): Boolean {
        return when (pref) {
            DARK -> true
            LIGHT -> false
            else -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                night == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }
}
