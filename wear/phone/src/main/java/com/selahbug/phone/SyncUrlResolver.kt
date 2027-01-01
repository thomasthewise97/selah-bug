package com.selahbug.phone

/**
 * Upgrade-safe sync URL selection.
 * A previously saved URL always wins, so a public APK with a blank baked-in
 * URL does not wipe the phone's existing sync configuration.
 */
object SyncUrlResolver {
    fun resolve(savedPrefs: String, stateUrl: String, bakedUrl: String): String {
        val saved = savedPrefs.trim()
        if (saved.isNotEmpty()) return saved
        val fromState = stateUrl.trim()
        if (fromState.isNotEmpty()) return fromState
        return bakedUrl.trim()
    }
}
