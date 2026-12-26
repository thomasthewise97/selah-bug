package com.selahbug.shared

import org.json.JSONObject

object StateJson {
    fun parseState(text: String): SelahState = SelahState.parse(text)

    fun parsePullResponse(text: String): PullResponse {
        val json = JSONObject(text)
        val data = json.optJSONObject("data")
        return PullResponse(
            success = json.optBoolean("success", false),
            updated = json.optLong("updated", 0L),
            data = data?.let { SelahState(it) }
        )
    }

    fun parsePushResponse(text: String): PushResponse {
        val json = JSONObject(text)
        return PushResponse(
            success = json.optBoolean("success", false),
            updated = json.optLong("updated", 0L)
        )
    }

    fun pushBody(state: SelahState, device: String): String {
        return JSONObject()
            .put("action", "sync")
            .put("data", JSONObject(state.json.toString()))
            .put("device", device.take(50))
            .toString()
    }
}

data class PullResponse(
    val success: Boolean,
    val updated: Long,
    val data: SelahState?
)

data class PushResponse(
    val success: Boolean,
    val updated: Long
)
