package com.selahbug.wear.data

import android.content.Context
import com.selahbug.shared.SelahState
import com.selahbug.shared.StateStore
import org.json.JSONArray

class PrefsStateStore(context: Context) : StateStore {
    private val prefs = context.applicationContext.getSharedPreferences("selah_bug", Context.MODE_PRIVATE)

    override fun load(): SelahState {
        val raw = prefs.getString(KEY_STATE, null)
        val state = if (raw.isNullOrBlank()) SelahState() else try {
            SelahState.parse(raw)
        } catch (_: Exception) {
            SelahState()
        }
        if (state.syncUrl.isBlank()) {
            val fallback = prefs.getString(KEY_SYNC_URL, "") ?: ""
            if (fallback.isNotBlank()) state.syncUrl = fallback
        }
        return state
    }

    override fun save(state: SelahState, dirty: Boolean) {
        prefs.edit()
            .putString(KEY_STATE, state.toJsonString())
            .putString(KEY_SYNC_URL, state.syncUrl)
            .putBoolean(KEY_DIRTY, dirty)
            .apply()
    }

    override fun isDirty(): Boolean = prefs.getBoolean(KEY_DIRTY, false)

    override fun loadDeletedStarts(): Set<Long> {
        val raw = prefs.getString(KEY_DELETED, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = mutableSetOf<Long>()
        for (i in 0 until arr.length()) out += arr.optLong(i)
        return out
    }

    override fun saveDeletedStarts(starts: Set<Long>) {
        val arr = JSONArray()
        starts.forEach { arr.put(it) }
        prefs.edit().putString(KEY_DELETED, arr.toString()).apply()
    }

    companion object {
        private const val KEY_STATE = "state"
        private const val KEY_SYNC_URL = "syncUrl"
        private const val KEY_DIRTY = "dirty"
        private const val KEY_DELETED = "deletedStarts"
    }
}
