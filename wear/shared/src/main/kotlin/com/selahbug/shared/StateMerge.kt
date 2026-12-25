package com.selahbug.shared

import org.json.JSONArray
import org.json.JSONObject

/**
 * Field-preserving merge so a watch/phone never drops remote keys it does not edit.
 *
 * Sleeps are unioned by start timestamp. Local deletions win over remote copies.
 * When [preferLocalClock] is true, the local currentSleepStart is kept.
 */
object StateMerge {
    fun merge(
        local: SelahState,
        remote: SelahState,
        deletedStarts: Set<Long> = emptySet(),
        preferLocalClock: Boolean = false
    ): SelahState {
        val merged = JSONObject(remote.json.toString())
        val localJson = local.json
        val keys = localJson.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!merged.has(key)) {
                merged.put(key, localJson.get(key))
            }
        }
        // Keep remote values for settings the watch may not edit, but never drop feeds/sleeps.
        if (!merged.has("feeds") || merged.isNull("feeds")) {
            merged.put("feeds", local.feedsArray())
        }
        merged.put("sleeps", mergeSleeps(local, remote, deletedStarts))
        if (preferLocalClock) {
            val start = local.currentSleepStart
            if (start == null) merged.put("currentSleepStart", JSONObject.NULL)
            else merged.put("currentSleepStart", start)
        }
        // Local sync URL stays on-device; remote blob should not clobber it.
        merged.put("syncUrl", local.syncUrl)
        if (local.lastSync > merged.optLong("lastSync", 0L)) {
            merged.put("lastSync", local.lastSync)
        }
        return SelahState(merged)
    }

    fun mergeSleeps(
        local: SelahState,
        remote: SelahState,
        deletedStarts: Set<Long>
    ): JSONArray {
        val byStart = linkedMapOf<Long, JSONObject>()
        for (session in remote.sleeps()) {
            if (session.start in deletedStarts) continue
            byStart[session.start] = session.toJson()
        }
        for (session in local.sleeps()) {
            if (session.start in deletedStarts) continue
            val existing = byStart[session.start]
            if (existing == null) {
                byStart[session.start] = session.toJson()
            } else {
                byStart[session.start] = preferComplete(existing, session.toJson())
            }
        }
        val arr = JSONArray()
        byStart.values.sortedBy { it.optLong("start") }.forEach { arr.put(it) }
        return arr
    }

    private fun preferComplete(a: JSONObject, b: JSONObject): JSONObject {
        val aEnd = a.has("end") && !a.isNull("end")
        val bEnd = b.has("end") && !b.isNull("end")
        val chosen = when {
            bEnd && !aEnd -> b
            aEnd && !bEnd -> a
            else -> b
        }
        val other = if (chosen === b) a else b
        val out = JSONObject(other.toString())
        val keys = chosen.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out.put(key, chosen.get(key))
        }
        return out
    }

    /**
     * Adopt a remote snapshot while keeping the local sync URL.
     * Used when the device has no unsynced mutations.
     */
    fun adoptRemote(local: SelahState, remote: SelahState, remoteUpdated: Long): SelahState {
        val adopted = JSONObject(remote.json.toString())
        adopted.put("syncUrl", local.syncUrl)
        if (remoteUpdated > 0) adopted.put("lastSync", remoteUpdated)
        val state = SelahState(adopted)
        state.normalize()
        return state
    }
}
