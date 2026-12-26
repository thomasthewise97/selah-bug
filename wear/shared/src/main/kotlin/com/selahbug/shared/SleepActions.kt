package com.selahbug.shared

object SleepActions {
    fun startSleep(state: SelahState, nowMs: Long = System.currentTimeMillis()): SelahState {
        val next = state.copy()
        if (next.currentSleepStart == null) {
            next.currentSleepStart = nowMs
            next.currentSleepType = SleepType.infer(nowMs)
            next.currentSleepNotes = ""
            next.applyPrediction(nowMs)
        }
        return next
    }

    fun endSleep(state: SelahState, nowMs: Long = System.currentTimeMillis()): SelahState {
        val next = state.copy()
        val start = next.currentSleepStart ?: return next
        val duration = Math.round((nowMs - start) / 60000.0).toInt()
        val raw = org.json.JSONObject()
            .put("start", start)
            .put("end", nowMs)
            .put("durationMin", duration)
            .put("type", next.currentSleepType)
        if (next.currentSleepNotes.isNotBlank()) raw.put("notes", next.currentSleepNotes)
        val sessions = next.sleeps().toMutableList()
        sessions += SleepSession(start, nowMs, duration, raw)
        next.setSleeps(sessions)
        next.currentSleepStart = null
        next.currentSleepNotes = ""
        next.applyPrediction(nowMs)
        return next
    }

    fun cancelSleep(state: SelahState, nowMs: Long = System.currentTimeMillis()): SelahState {
        val next = state.copy()
        next.currentSleepStart = null
        next.currentSleepNotes = ""
        next.applyPrediction(nowMs)
        return next
    }

    fun editActiveSleep(
        state: SelahState,
        newStart: Long,
        type: String,
        notes: String,
        nowMs: Long = System.currentTimeMillis()
    ): SelahState {
        val next = setStart(state, newStart, nowMs)
        if (next.currentSleepStart == null) return next
        next.currentSleepType = type
        next.currentSleepNotes = notes.trim()
        return next
    }

    fun adjustStart(state: SelahState, deltaMin: Int, nowMs: Long = System.currentTimeMillis()): SelahState {
        val start = state.currentSleepStart ?: return state
        return setStart(state, start + deltaMin * 60000L, nowMs)
    }

    fun setStart(state: SelahState, ts: Long, nowMs: Long = System.currentTimeMillis()): SelahState {
        val next = state.copy()
        if (next.currentSleepStart == null) return next
        if (ts > nowMs + 1000) return next
        next.currentSleepStart = minOf(ts, nowMs)
        return next
    }

    fun deleteSleep(state: SelahState, start: Long, nowMs: Long = System.currentTimeMillis()): SelahState {
        val next = state.copy()
        next.setSleeps(next.sleeps().filter { it.start != start })
        next.applyPrediction(nowMs)
        return next
    }

    fun editSleep(
        state: SelahState,
        originalStart: Long,
        newStart: Long,
        newEnd: Long,
        nowMs: Long = System.currentTimeMillis()
    ): SelahState {
        val next = state.copy()
        if (newEnd <= newStart) return next
        val updated = next.sleeps().map { session ->
            if (session.start != originalStart) session
            else SleepSession(
                start = newStart,
                end = newEnd,
                durationMin = Math.round((newEnd - newStart) / 60000.0).toInt(),
                raw = session.raw
            )
        }
        next.setSleeps(updated)
        next.applyPrediction(nowMs)
        return next
    }
}
