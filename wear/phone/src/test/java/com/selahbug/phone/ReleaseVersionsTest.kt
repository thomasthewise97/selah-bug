package com.selahbug.phone

import com.selahbug.phone.update.ReleaseVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionsTest {
    @Test
    fun parsesPlainAndPrefixedTags() {
        assertEquals("1.3", ReleaseVersions.normalize("v1.3"))
        assertEquals("1.3", ReleaseVersions.normalize("phone-v1.3"))
        assertEquals("1.3", ReleaseVersions.normalize("phone-1.3"))
        assertEquals("1.2", ReleaseVersions.normalize("1.2"))
    }

    @Test
    fun comparesSemverAgainstInstalledVersion() {
        assertTrue(ReleaseVersions.isNewer("v1.3", "1.2"))
        assertTrue(ReleaseVersions.isNewer("phone-v1.3", "1.2"))
        assertFalse(ReleaseVersions.isNewer("v1.2", "1.2"))
        assertFalse(ReleaseVersions.isNewer("phone-v1.1", "1.2"))
        assertTrue(ReleaseVersions.compare("1.10", "1.9") > 0)
    }

    @Test
    fun matchesPhoneApkAssetsOnly() {
        assertEquals(
            "selah-bug-phone.apk",
            ReleaseVersions.findPhoneApk(listOf("selah-bug-wear.apk", "selah-bug-phone.apk"))
        )
        assertEquals(
            "selah-bug-phone-v1.3.apk",
            ReleaseVersions.findPhoneApk(listOf("notes.txt", "selah-bug-phone-v1.3.apk"))
        )
        assertNull(ReleaseVersions.findPhoneApk(listOf("selah-bug-wear.apk", "readme.md")))
    }
}
