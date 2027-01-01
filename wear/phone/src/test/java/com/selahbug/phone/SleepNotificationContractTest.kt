package com.selahbug.phone

import com.selahbug.phone.timer.SleepTimerService
import com.selahbug.shared.SleepChronometer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepNotificationContractTest {
    @Test
    fun editIntentExtraAndActionsAreStable() {
        assertEquals("edit_active_sleep", MainActivity.EXTRA_EDIT_ACTIVE_SLEEP)
        assertEquals("com.selahbug.phone.EDIT_SLEEP", SleepTimerService.ACTION_EDIT)
        assertEquals("com.selahbug.phone.END_SLEEP", SleepTimerService.ACTION_END)
    }

    @Test
    fun chronometerFormatsMatchPixelClockStyle() {
        assertEquals("00:09", SleepChronometer.formatElapsed(9_000L))
        assertEquals("12:34", SleepChronometer.formatElapsed(754_000L))
        assertTrue(SleepChronometer.formatElapsed(3_661_000L).startsWith("1:"))
    }
}
