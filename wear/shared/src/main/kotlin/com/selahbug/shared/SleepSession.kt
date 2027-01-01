package com.selahbug.shared

import org.json.JSONObject

data class SleepSession(
    val start: Long,
    val end: Long?,
    val durationMin: Int?,
    val raw: JSONObject = JSONObject()
) {
    fun toJson(): JSONObject {
        val obj = JSONObject(raw.toString())
        obj.put("start", start)
        if (end != null) obj.put("end", end) else obj.remove("end")
        if (durationMin != null) obj.put("durationMin", durationMin) else obj.remove("durationMin")
        return obj
    }

    companion object {
        fun fromJson(obj: JSONObject): SleepSession? {
            val start = obj.optLongOrNull("start") ?: return null
            val end = obj.optLongOrNull("end")
            val duration = if (obj.has("durationMin") && !obj.isNull("durationMin")) {
                obj.optInt("durationMin")
            } else if (end != null) {
                Math.round((end - start) / 60000.0).toInt()
            } else {
                null
            }
            return SleepSession(start, end, duration, JSONObject(obj.toString()))
        }
    }
}

internal fun JSONObject.optLongOrNull(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    val value = opt(key) ?: return null
    return when (value) {
        is Number -> value.toLong().takeIf { it != 0L || value.toDouble() == 0.0 }
        is String -> value.toLongOrNull()
        else -> null
    }?.let { if (it == 0L && key == "currentSleepStart") null else it }
}
