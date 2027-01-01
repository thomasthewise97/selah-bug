package com.selahbug.shared

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

data class WakeBracket(
    val upTo: Double?,
    val min: Int,
    val def: Int,
    val max: Int
)

data class WakeWindowResult(
    val value: Int,
    val mode: String,
    val gaps: Int,
    val bracket: WakeBracket,
    val factor: Double
)

data class NapPrediction(
    val lastWake: Long?,
    val wakeWindowMin: Int,
    val nextNapAt: Long?,
    val mode: String,
    val gaps: Int
)

/**
 * Port of the SweetSpot-style wake window logic in index.html.
 */
object NapPredictor {
    val WAKE_BRACKETS = listOf(
        WakeBracket(1.0, 35, 50, 70),
        WakeBracket(2.0, 45, 65, 90),
        WakeBracket(3.0, 60, 85, 105),
        WakeBracket(4.0, 75, 95, 120),
        WakeBracket(5.0, 90, 115, 135),
        WakeBracket(7.0, 105, 135, 165),
        WakeBracket(10.0, 135, 165, 210),
        WakeBracket(14.0, 180, 210, 270),
        WakeBracket(null, 240, 300, 360)
    )

    fun getAgeMonths(birthdate: String, atMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Double? {
        if (birthdate.isBlank()) return null
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(birthdate)
        val birthMs = if (match != null) {
            val cal = Calendar.getInstance(timeZone)
            cal.set(Calendar.YEAR, match.groupValues[1].toInt())
            cal.set(Calendar.MONTH, match.groupValues[2].toInt() - 1)
            cal.set(Calendar.DAY_OF_MONTH, match.groupValues[3].toInt())
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } else {
            return null
        }
        val months = (atMs - birthMs) / (1000.0 * 60 * 60 * 24 * 30.4375)
        return max(0.0, months)
    }

    fun getWakeBracket(birthdate: String, atMs: Long, timeZone: TimeZone = TimeZone.getDefault()): WakeBracket {
        val age = getAgeMonths(birthdate, atMs, timeZone)
            ?: return WakeBracket(null, 45, 90, 150)
        for (b in WAKE_BRACKETS) {
            val upTo = b.upTo ?: return b
            if (age < upTo) return b
        }
        return WAKE_BRACKETS.last()
    }

    fun median(values: List<Double>): Double {
        val a = values.sorted()
        val mid = a.size / 2
        return if (a.size % 2 == 1) a[mid] else (a[mid - 1] + a[mid]) / 2.0
    }

    fun clampNum(v: Double, lo: Double, hi: Double): Double = min(hi, max(lo, v))

    fun getRecentWakeGaps(
        state: SelahState,
        bracket: WakeBracket,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Pair<Double, Long>> {
        val since = nowMs - 5L * 24 * 60 * 60000
        val sleeps = state.sleeps().filter { it.end != null }.sortedBy { it.start }
        val gaps = mutableListOf<Pair<Double, Long>>()
        for (i in 1 until sleeps.size) {
            val wakeAt = sleeps[i - 1].end ?: continue
            val nextStart = sleeps[i].start
            if (wakeAt < since) continue
            val gap = (nextStart - wakeAt) / 60000.0
            if (gap < 15) continue
            if (gap > bracket.max * 1.75) continue
            val hr = hourOfDay(wakeAt, timeZone)
            if (hr >= 19 || hr < 6) continue
            gaps += gap to wakeAt
        }
        return gaps
    }

    fun computeBaseWakeWindow(
        state: SelahState,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Triple<Double, String, Pair<Int, WakeBracket>> {
        val bracket = getWakeBracket(state.birthdate, nowMs, timeZone)
        if (state.wakeWindowMode == "manual" && (state.manualWakeWindow ?: 0) > 0) {
            return Triple(state.manualWakeWindow!!.toDouble(), "manual", 0 to bracket)
        }
        val gaps = getRecentWakeGaps(state, bracket, nowMs, timeZone)
        if (gaps.isEmpty()) return Triple(bracket.def.toDouble(), "auto", 0 to bracket)
        var vals = gaps.map { it.first }
        if (vals.size >= 4) {
            val med = median(vals)
            val trimmed = vals.filter { it >= med * 0.6 && it <= med * 1.5 }
            if (trimmed.isNotEmpty()) vals = trimmed
        }
        vals = vals.map { clampNum(it, bracket.min.toDouble(), bracket.max.toDouble()) }
        val avg = vals.average()
        val w = min(1.0, gaps.size / 8.0)
        val base = bracket.def + w * (avg - bracket.def)
        return Triple(clampNum(base, bracket.min.toDouble(), bracket.max.toDouble()), "auto", gaps.size to bracket)
    }

    fun timeOfDayFactor(wakeMs: Long?, timeZone: TimeZone = TimeZone.getDefault()): Double {
        if (wakeMs == null) return 1.0
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = wakeMs
        val hr = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0
        if (hr < 10) return 0.90
        if (hr < 15) return 1.00
        return 1.10
    }

    fun computeEffectiveWakeWindow(
        state: SelahState,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): WakeWindowResult {
        val (base, mode, gapsAndBracket) = computeBaseWakeWindow(state, nowMs, timeZone)
        val (gaps, bracket) = gapsAndBracket
        if (mode == "manual") {
            return WakeWindowResult(jsRound(base).toInt(), "manual", 0, bracket, 1.0)
        }
        val lastWake = state.lastWake()
        val factor = timeOfDayFactor(lastWake, timeZone)
        var v = jsRound((base * factor) / 5.0) * 5
        v = clampNum(v, bracket.min.toDouble(), bracket.max.toDouble())
        return WakeWindowResult(v.toInt(), "auto", gaps, bracket, factor)
    }

    fun predict(state: SelahState, nowMs: Long = System.currentTimeMillis()): NapPrediction {
        val eff = computeEffectiveWakeWindow(state, nowMs)
        val lastWake = state.lastWake()
        val next = if (state.currentSleepStart == null && lastWake != null) {
            lastWake + eff.value * 60000L
        } else {
            null
        }
        return NapPrediction(lastWake, eff.value, next, eff.mode, eff.gaps)
    }

    private fun hourOfDay(ms: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = ms
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    /** JavaScript Math.round for positive numbers. */
    fun jsRound(v: Double): Double = kotlin.math.floor(v + 0.5)
}
