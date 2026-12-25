package com.selahbug.shared

/**
 * In-memory + persisted Selah state with pull-merge-push sync.
 */
class SelahRepository(
    private val store: StateStore,
    private val client: AppsScriptClient = AppsScriptClient(),
    private val deviceLabel: String = "Selah native"
) {
    @Volatile
    var state: SelahState = store.load()
        private set

    @Volatile
    var dirty: Boolean = store.isDirty()
        private set

    private val deletedStarts: MutableSet<Long> = store.loadDeletedStarts().toMutableSet()

    @Synchronized
    fun reload() {
        state = store.load()
        dirty = store.isDirty()
        deletedStarts.clear()
        deletedStarts.addAll(store.loadDeletedStarts())
    }

    @Synchronized
    fun setSyncUrl(url: String) {
        val next = state.copy()
        next.syncUrl = url.trim()
        persist(next, dirty)
    }

    @Synchronized
    fun updateSettings(mutator: (SelahState) -> Unit): SelahState {
        val next = state.copy()
        mutator(next)
        next.normalize()
        next.applyPrediction()
        persist(next, true)
        return next
    }

    @Synchronized
    fun mutate(block: (SelahState) -> SelahState): SelahState {
        val next = block(state)
        persist(next, true)
        return next
    }

    @Synchronized
    fun deleteSleep(start: Long): SelahState {
        deletedStarts += start
        store.saveDeletedStarts(deletedStarts)
        val next = SleepActions.deleteSleep(state, start)
        persist(next, true)
        return next
    }

    fun syncUrl(): String = state.syncUrl

    /**
     * Pull remote state. If local has unsynced edits, merge instead of clobbering.
     */
    @Synchronized
    fun pull(force: Boolean = true): SyncResult {
        val url = state.syncUrl
        if (url.isBlank()) return SyncResult(false, "Sync URL not set")
        return try {
            val text = client.get(url)
            val parsed = StateJson.parsePullResponse(text)
            if (!parsed.success || parsed.data == null) {
                return SyncResult(false, "Sync failed")
            }
            val remote = parsed.data
            if (dirty) {
                val merged = StateMerge.merge(state, remote, deletedStarts, preferLocalClock = true)
                merged.lastSync = parsed.updated.takeIf { it > 0 } ?: merged.lastSync
                persist(merged, true)
            } else if (force || parsed.updated > state.lastSync) {
                persist(StateMerge.adoptRemote(state, remote, parsed.updated), false)
            }
            SyncResult(true, "Synced")
        } catch (e: Exception) {
            SyncResult(false, e.message ?: "Sync error")
        }
    }

    @Synchronized
    fun push(): SyncResult {
        val url = state.syncUrl
        if (url.isBlank()) return SyncResult(false, "Sync URL not set")
        return try {
            val text = client.post(url, StateJson.pushBody(state, deviceLabel))
            val parsed = StateJson.parsePushResponse(text)
            if (parsed.success) {
                val next = state.copy()
                if (parsed.updated > 0) next.lastSync = parsed.updated
                persist(next, false)
                deletedStarts.clear()
                store.saveDeletedStarts(emptySet())
                SyncResult(true, "Synced just now")
            } else {
                SyncResult(false, "Sync failed")
            }
        } catch (e: Exception) {
            SyncResult(false, e.message ?: "Sync error")
        }
    }

    /** Fetch/merge latest remote state, then push local mutations. */
    fun syncNow(): SyncResult {
        val pulled = pull(force = true)
        if (!pulled.ok && dirty) {
            // Still try to push local work if pull failed.
        }
        return if (dirty || pulled.ok) {
            val pushed = push()
            if (pushed.ok) pushed else if (pulled.ok) pulled else pushed
        } else {
            pulled
        }
    }

    fun mutateAndSync(block: (SelahState) -> SelahState): SyncResult {
        pull(force = true)
        mutate(block)
        return push()
    }

    fun deleteAndSync(start: Long): SyncResult {
        pull(force = true)
        deleteSleep(start)
        return push()
    }

    private fun persist(next: SelahState, isDirty: Boolean) {
        state = next
        dirty = isDirty
        store.save(next, isDirty)
    }
}

data class SyncResult(val ok: Boolean, val message: String)

interface StateStore {
    fun load(): SelahState
    fun save(state: SelahState, dirty: Boolean)
    fun isDirty(): Boolean
    fun loadDeletedStarts(): Set<Long>
    fun saveDeletedStarts(starts: Set<Long>)
}
