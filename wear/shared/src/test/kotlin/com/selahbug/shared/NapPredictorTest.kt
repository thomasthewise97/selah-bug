package com.selahbug.shared

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NapPredictorTest {
    private val tz: TimeZone = TimeZone.getTimeZone("America/New_York")

    @Before
    fun setTz() {
        TimeZone.setDefault(tz)
    }

    private fun ts(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(tz)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.set(Calendar.DAY_OF_MONTH, day)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun state(
        birthdate: String,
        nowUnused: Long = 0,
        mode: String = "auto",
        manual: Int? = null,
        sleeps: List<SleepSession> = emptyList()
    ): SelahState {
        val json = SelahState.defaultJson()
        json.put("birthdate", birthdate)
        json.put("wakeWindowMode", mode)
        if (manual != null) json.put("manualWakeWindow", manual)
        val arr = JSONArray()
        sleeps.forEach { arr.put(it.toJson()) }
        json.put("sleeps", arr)
        return SelahState(json)
    }

    private fun sleep(start: Long, end: Long) =
        SleepSession(start, end, Math.round((end - start) / 60000.0).toInt())

    @Test
    fun noBirthdateUsesDefaultBracket() {
        val s = state("", sleeps = emptyList())
        val now = ts(2026, 6, 15, 14, 0)
        val eff = NapPredictor.computeEffectiveWakeWindow(s, now, tz)
        assertEquals(90, eff.value)
        assertEquals("auto", eff.mode)
        assertEquals(0, eff.gaps)
        assertNull(NapPredictor.predict(s, now).nextNapAt)
    }

    @Test
    fun twoMonthMorningFactorMatchesWebApp() {
        val s = state(
            "2026-04-15",
            sleeps = listOf(sleep(ts(2026, 6, 15, 6, 0), ts(2026, 6, 15, 8, 0)))
        )
        val now = ts(2026, 6, 15, 9, 0)
        val age = NapPredictor.getAgeMonths("2026-04-15", now, tz)!!
        assertEquals(true, age >= 2.0 && age < 3.0)
        val eff = NapPredictor.computeEffectiveWakeWindow(s, now, tz)
        assertEquals(85, NapPredictor.computeBaseWakeWindow(s, now, tz).first.toInt())
        assertEquals(0.9, eff.factor, 0.0001)
        assertEquals(75, eff.value)
        assertEquals(ts(2026, 6, 15, 8, 0) + 75 * 60000L, NapPredictor.predict(s, now).nextNapAt)
    }

    @Test
    fun twoMonthMiddayAndAfternoonFactorsMatchWebApp() {
        val midday = state(
            "2026-04-15",
            sleeps = listOf(sleep(ts(2026, 6, 15, 9, 0), ts(2026, 6, 15, 11, 0)))
        )
        val afternoon = state(
            "2026-04-15",
            sleeps = listOf(sleep(ts(2026, 6, 15, 14, 0), ts(2026, 6, 15, 16, 0)))
        )
        val midEff = NapPredictor.computeEffectiveWakeWindow(midday, ts(2026, 6, 15, 12, 30), tz)
        val aftEff = NapPredictor.computeEffectiveWakeWindow(afternoon, ts(2026, 6, 15, 17, 0), tz)
        assertEquals(1.0, midEff.factor, 0.0001)
        assertEquals(85, midEff.value)
        assertEquals(1.1, aftEff.factor, 0.0001)
        assertEquals(95, aftEff.value)
    }

    @Test
    fun manualModeIgnoresTimeOfDay() {
        val s = state(
            "2026-04-15",
            mode = "manual",
            manual = 90,
            sleeps = listOf(sleep(ts(2026, 6, 15, 14, 0), ts(2026, 6, 15, 16, 0)))
        )
        val eff = NapPredictor.computeEffectiveWakeWindow(s, ts(2026, 6, 15, 17, 0), tz)
        assertEquals("manual", eff.mode)
        assertEquals(90, eff.value)
        assertEquals(1.0, eff.factor, 0.0001)
    }

    @Test
    fun fiveDaySmoothingMatchesWebApp() {
        val sleeps = mutableListOf<SleepSession>()
        for (d in 10..14) {
            sleeps += sleep(ts(2026, 6, d, 8, 0), ts(2026, 6, d, 9, 20))
            sleeps += sleep(ts(2026, 6, d, 10, 40), ts(2026, 6, d, 12, 0))
            sleeps += sleep(ts(2026, 6, d, 13, 20), ts(2026, 6, d, 14, 40))
        }
        val s = state("2026-03-10", sleeps = sleeps)
        val now = ts(2026, 6, 15, 10, 0)
        val age = NapPredictor.getAgeMonths("2026-03-10", now, tz)!!
        assertEquals(true, age >= 3.0 && age < 4.0)
        val base = NapPredictor.computeBaseWakeWindow(s, now, tz)
        assertEquals(80.0, base.first, 0.001)
        assertEquals(9, base.third.first)
        val eff = NapPredictor.computeEffectiveWakeWindow(s, now, tz)
        assertEquals(80, eff.value)
        assertEquals(1.0, eff.factor, 0.0001)
    }

    @Test
    fun nightWakingsAreExcludedFromGaps() {
        val s = state(
            "2026-04-15",
            sleeps = listOf(
                sleep(ts(2026, 6, 14, 19, 0), ts(2026, 6, 14, 20, 0)),
                sleep(ts(2026, 6, 14, 22, 0), ts(2026, 6, 15, 6, 30))
            )
        )
        val now = ts(2026, 6, 15, 8, 0)
        val base = NapPredictor.computeBaseWakeWindow(s, now, tz)
        assertEquals(0, base.third.first)
        val eff = NapPredictor.computeEffectiveWakeWindow(s, now, tz)
        assertEquals(0.9, eff.factor, 0.0001)
        assertEquals(75, eff.value)
    }

    @Test
    fun newbornAndEightMonthDefaults() {
        val newborn = state(
            "2026-06-01",
            sleeps = listOf(sleep(ts(2026, 6, 15, 9, 0), ts(2026, 6, 15, 10, 30)))
        )
        val eight = state(
            "2025-10-15",
            sleeps = listOf(sleep(ts(2026, 6, 15, 9, 0), ts(2026, 6, 15, 11, 0)))
        )
        val nEff = NapPredictor.computeEffectiveWakeWindow(newborn, ts(2026, 6, 15, 12, 0), tz)
        val eEff = NapPredictor.computeEffectiveWakeWindow(eight, ts(2026, 6, 15, 12, 0), tz)
        assertEquals(50, nEff.value)
        assertEquals(165, eEff.value)
    }
}
