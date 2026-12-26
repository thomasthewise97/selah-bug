package com.selahbug.shared

import org.json.JSONArray
import org.json.JSONObject

/**
 * Field-preserving view over the Selah Bug JSON blob used by the web app
 * and Google Apps Script sync.
 */
class SelahState(raw: JSONObject = defaultJson()) {
    val json: JSONObject = JSONObject(raw.toString())

    init {
        normalize()
    }

    fun copy(): SelahState = SelahState(JSONObject(json.toString()))

    fun toJsonString(): String = json.toString()

    var name: String
        get() = json.optString("name", "Selah").ifBlank { "Selah" }
        set(value) { json.put("name", value) }

    var birthdate: String
        get() = json.optString("birthdate", "")
        set(value) { json.put("birthdate", value) }

    var feedInterval: Int
        get() = json.optInt("feedInterval", 180).let { if (it < 60) 180 else it }
        set(value) { json.put("feedInterval", value) }

    var wakeWindow: Int
        get() = json.optInt("wakeWindow", 90)
        set(value) { json.put("wakeWindow", value) }

    var wakeWindowMode: String
        get() = if (json.optString("wakeWindowMode") == "manual") "manual" else "auto"
        set(value) { json.put("wakeWindowMode", if (value == "manual") "manual" else "auto") }

    var manualWakeWindow: Int?
        get() {
            if (!json.has("manualWakeWindow") || json.isNull("manualWakeWindow")) return null
            val n = json.optInt("manualWakeWindow", 0)
            return if (n > 0) n else null
        }
        set(value) {
            if (value == null) json.put("manualWakeWindow", JSONObject.NULL)
            else json.put("manualWakeWindow", value)
        }

    var notifyLeadMin: Int
        get() = json.optInt("notifyLeadMin", 15).let { if (it > 0) it else 15 }
        set(value) { json.put("notifyLeadMin", value) }

    var currentSleepStart: Long?
        get() = json.optLongOrNull("currentSleepStart")
        set(value) {
            if (value == null) json.put("currentSleepStart", JSONObject.NULL)
            else json.put("currentSleepStart", value)
        }

    var currentSleepType: String
        get() = SleepType.normalize(json.optString("currentSleepType", ""))
        set(value) { json.put("currentSleepType", SleepType.normalize(value)) }

    var currentSleepNotes: String
        get() = json.optString("currentSleepNotes", "")
        set(value) { json.put("currentSleepNotes", value) }

    var lastSync: Long
        get() = json.optLong("lastSync", 0L)
        set(value) { json.put("lastSync", value) }

    var syncUrl: String
        get() = json.optString("syncUrl", "")
        set(value) { json.put("syncUrl", value) }

    var ageMonths: Double?
        get() = if (json.has("ageMonths") && !json.isNull("ageMonths")) json.optDouble("ageMonths") else null
        set(value) {
            if (value == null) json.remove("ageMonths")
            else json.put("ageMonths", value)
        }

    fun sleeps(): List<SleepSession> {
        val arr = json.optJSONArray("sleeps") ?: JSONArray()
        val out = mutableListOf<SleepSession>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            SleepSession.fromJson(obj)?.let { out += it }
        }
        return out
    }

    fun setSleeps(sessions: List<SleepSession>) {
        val arr = JSONArray()
        sessions.sortedBy { it.start }.forEach { arr.put(it.toJson()) }
        json.put("sleeps", arr)
    }

    fun feedsArray(): JSONArray = json.optJSONArray("feeds") ?: JSONArray()

    fun lastWake(): Long? {
        var last: Long? = null
        for (s in sleeps()) {
            val end = s.end ?: continue
            if (last == null || end > last) last = end
        }
        return last
    }

    fun normalize() {
        if (json.optJSONArray("feeds") == null) json.put("feeds", JSONArray())
        if (json.optJSONArray("sleeps") == null) json.put("sleeps", JSONArray())
        if (json.optString("wakeWindowMode") != "manual") json.put("wakeWindowMode", "auto")
        if (!json.has("name") || json.optString("name").isBlank()) json.put("name", "Selah")
        if (!json.has("feedInterval")) json.put("feedInterval", 180)
        if (!json.has("wakeWindow")) json.put("wakeWindow", 90)
        if (!json.has("notifyLeadMin")) json.put("notifyLeadMin", 15)
        if (!json.has("birthdate")) json.put("birthdate", "")
        if (!json.has("currentSleepStart")) json.put("currentSleepStart", JSONObject.NULL)
        if (!json.has("manualWakeWindow")) json.put("manualWakeWindow", JSONObject.NULL)
        if (!json.has("syncUrl")) json.put("syncUrl", "")
        if (!json.has("lastSync")) json.put("lastSync", 0)
        currentSleepStart = currentSleepStart
    }

    fun applyPrediction(nowMs: Long = System.currentTimeMillis()) {
        val age = NapPredictor.getAgeMonths(birthdate, nowMs)
        if (age != null) ageMonths = Math.round(age * 10.0) / 10.0
        val recent = feedsArray()
        if (recent.length() >= 2) {
            val startIdx = maxOf(0, recent.length() - 6)
            val intervals = mutableListOf<Double>()
            for (i in startIdx + 1 until recent.length()) {
                val a = recent.optJSONObject(i - 1)?.optLongOrNull("time") ?: continue
                val b = recent.optJSONObject(i)?.optLongOrNull("time") ?: continue
                intervals += (b - a) / 60000.0
            }
            if (intervals.isNotEmpty()) {
                val avg = intervals.average()
                if (avg > 60 && avg < 360) feedInterval = (Math.round(avg / 15.0) * 15).toInt()
            }
        }
        if (feedInterval < 60) feedInterval = 180
        val eff = NapPredictor.computeEffectiveWakeWindow(this, nowMs)
        wakeWindow = eff.value
        json.put(
            "wakeWindowInfo",
            JSONObject()
                .put("mode", eff.mode)
                .put("gaps", eff.gaps)
                .put("factor", eff.factor)
        )
    }

    companion object {
        fun defaultJson(): JSONObject = JSONObject()
            .put("name", "Selah")
            .put("birthdate", "")
            .put("feedInterval", 180)
            .put("wakeWindow", 90)
            .put("wakeWindowMode", "auto")
            .put("manualWakeWindow", JSONObject.NULL)
            .put("notifyLeadMin", 15)
            .put("sleeps", JSONArray())
            .put("feeds", JSONArray())
            .put("currentSleepStart", JSONObject.NULL)
            .put("syncUrl", "")
            .put("lastSync", 0)

        fun parse(text: String): SelahState = SelahState(JSONObject(text))
    }
}
