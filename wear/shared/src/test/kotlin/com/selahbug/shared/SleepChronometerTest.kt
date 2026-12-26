package com.selahbug.shared

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SleepChronometerTest {
    @Test
    fun chronometerBaseCountsUpFromSleepStart() {
        val start = 1_000_000L
        val now = 1_000_000L + 125_000L
        val elapsedRealtime = 50_000L
        val base = SleepChronometer.baseElapsedRealtime(start, now, elapsedRealtime)
        assertEquals(50_000L - 125_000L, base)
        assertEquals("02:05", SleepChronometer.formatElapsed(125_000L))
        assertEquals("1:02:03", SleepChronometer.formatElapsed(3_723_000L))
    }

    @Test
    fun infersNapAndNightFromStartHour() {
        val tz = TimeZone.getTimeZone("America/New_York")
        fun ts(hour: Int): Long {
            val cal = Calendar.getInstance(tz)
            cal.set(2026, Calendar.JUNE, 15, hour, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        assertEquals(SleepType.NAP, SleepType.infer(ts(13), tz))
        assertEquals(SleepType.NIGHT, SleepType.infer(ts(20), tz))
        assertEquals(SleepType.NIGHT, SleepType.infer(ts(2), tz))
        assertEquals("Nap", SleepType.label("nap"))
        assertEquals("Night sleep", SleepType.label("night"))
    }

    @Test
    fun endingSleepKeepsTypeAndNotesOnTheSavedSession() {
        val started = SleepActions.startSleep(SelahState(), 1_700_000_000_000L)
        val edited = SleepActions.editActiveSleep(started, 1_700_000_000_000L, SleepType.NIGHT, "settled late")
        val ended = SleepActions.endSleep(edited, 1_700_000_000_000L + 45 * 60000L)
        val session = ended.sleeps().single()
        assertEquals("night", session.raw.getString("type"))
        assertEquals("settled late", session.raw.getString("notes"))
        assertEquals(45, session.durationMin)
    }
}
