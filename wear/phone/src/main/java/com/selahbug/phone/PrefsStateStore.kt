package com.selahbug.phone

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
        state.syncUrl = resolveSyncUrl(state.syncUrl)
        return state
    }

    override fun save(state: SelahState, dirty: Boolean) {
        val url = state.syncUrl.trim()
        prefs.edit()
            .putString(KEY_STATE, state.toJsonString())
            .putString(KEY_SYNC_URL, url)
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

    fun resolveSyncUrl(stateUrl: String = ""): String {
        val saved = prefs.getString(KEY_SYNC_URL, "")?.trim().orEmpty()
        if (saved.isNotBlank()) return saved
        val fromState = stateUrl.trim()
        if (fromState.isNotBlank()) {
            prefs.edit().putString(KEY_SYNC_URL, fromState).apply()
            return fromState
        }
        val baked = BuildConfig.SELAH_SYNC_URL.trim()
        if (baked.isNotBlank()) {
            prefs.edit().putString(KEY_SYNC_URL, baked).apply()
            return baked
        }
        return ""
    }

    companion object {
        private const val KEY_STATE = "state"
        private const val KEY_SYNC_URL = "syncUrl"
        private const val KEY_DIRTY = "dirty"
        private const val KEY_DELETED = "deletedStarts"
    }
}
