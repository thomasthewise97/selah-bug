package com.selahbug.shared

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object TimeFormat {
    fun clock(elapsedMs: Long): String {
        var s = maxOf(0L, elapsedMs / 1000)
        val h = s / 3600
        val m = (s % 3600) / 60
        s %= 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun durationMin(mins: Int): String {
        if (mins < 60) return "${mins}m"
        val h = mins / 60
        val m = mins % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }

    fun durationMs(ms: Long): String {
        val mins = maxOf(0, (ms / 60000).toInt())
        return durationMin(mins)
    }

    fun timeOfDay(ts: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
    }

    fun dateTime(ts: Long): String {
        return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(ts))
    }

    fun relativeSync(lastSync: Long, now: Long = System.currentTimeMillis()): String {
        if (lastSync <= 0L) return "Not synced yet"
        val delta = now - lastSync
        return when {
            delta < 15_000 -> "Synced just now"
            delta < 60_000 -> "Synced ${(delta / 1000)}s ago"
            delta < 3_600_000 -> "Synced ${TimeUnit.MILLISECONDS.toMinutes(delta)}m ago"
            else -> "Synced ${timeOfDay(lastSync)}"
        }
    }
}
