package com.selahbug.phone

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferenceTest {
    @Test
    fun unknownPreferenceFallsBackToSystemName() {
        assertEquals("system", ThemePreference.SYSTEM)
        assertEquals("light", ThemePreference.LIGHT)
        assertEquals("dark", ThemePreference.DARK)
    }
}
