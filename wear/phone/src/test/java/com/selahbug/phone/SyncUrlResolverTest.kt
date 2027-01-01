package com.selahbug.phone

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncUrlResolverTest {
    @Test
    fun upgradeKeepsSavedUrlWhenPublicApkHasBlankBakedUrl() {
        val saved = "https://example.invalid/saved-sync"
        assertEquals(
            saved,
            SyncUrlResolver.resolve(
                savedPrefs = saved,
                stateUrl = "https://example.invalid/state-sync",
                bakedUrl = ""
            )
        )
    }

    @Test
    fun upgradeKeepsStateUrlWhenPrefsAreEmptyAndPublicApkHasNoBakedUrl() {
        val stateUrl = "https://example.invalid/state-sync"
        assertEquals(
            stateUrl,
            SyncUrlResolver.resolve(savedPrefs = "", stateUrl = stateUrl, bakedUrl = "")
        )
    }

    @Test
    fun firstInstallUsesBakedUrlOnlyWhenNothingIsSaved() {
        assertEquals(
            "https://example.invalid/baked",
            SyncUrlResolver.resolve(savedPrefs = "", stateUrl = "", bakedUrl = "https://example.invalid/baked")
        )
    }
}
