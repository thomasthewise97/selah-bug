package com.selahbug.shared

import java.util.Calendar
import java.util.TimeZone

object SleepChronometer {
    /**
     * Chronometer base in elapsedRealtime so the view counts up from [startMs].
     */
    fun baseElapsedRealtime(startMs: Long, nowMs: Long, elapsedRealtimeMs: Long): Long {
        val elapsed = (nowMs - startMs).coerceAtLeast(0L)
        return elapsedRealtimeMs - elapsed
    }

    fun formatElapsed(elapsedMs: Long): String {
        var totalSec = (elapsedMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }
}

object SleepType {
    const val NAP = "nap"
    const val NIGHT = "night"

    fun infer(startMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = startMs
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return if (hour >= 19 || hour < 6) NIGHT else NAP
    }

    fun normalize(value: String?): String = if (value == NIGHT) NIGHT else NAP

    fun label(value: String?): String = if (normalize(value) == NIGHT) "Night sleep" else "Nap"
}
