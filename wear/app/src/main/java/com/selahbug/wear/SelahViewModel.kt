package com.selahbug.wear

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.selahbug.shared.NapPredictor
import com.selahbug.shared.SelahRepository
import com.selahbug.shared.SelahState
import com.selahbug.shared.SleepActions
import com.selahbug.shared.TimeFormat
import com.selahbug.wear.data.PrefsStateStore
import com.selahbug.wear.tile.SelahTileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WearUiState(
    val state: SelahState = SelahState(),
    val nowMs: Long = System.currentTimeMillis(),
    val syncMessage: String = "Not synced yet",
    val syncing: Boolean = false,
    val confirmCancel: Boolean = false,
    val pendingDeleteStart: Long? = null,
    val showSettings: Boolean = false,
    val settingsUrl: String = ""
)

class SelahViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SelahRepository(
        store = PrefsStateStore(app),
        deviceLabel = "Selah Wear"
    )

    private val _ui = MutableStateFlow(
        WearUiState(
            state = repo.state,
            settingsUrl = repo.state.syncUrl.ifBlank { BuildConfig.DEFAULT_SYNC_URL }
        )
    )
    val ui: StateFlow<WearUiState> = _ui

    init {
        if (repo.state.syncUrl.isBlank() && BuildConfig.DEFAULT_SYNC_URL.isNotBlank()) {
            repo.setSyncUrl(BuildConfig.DEFAULT_SYNC_URL)
        }
        refreshUi()
        viewModelScope.launch {
            while (isActive) {
                _ui.update { it.copy(nowMs = System.currentTimeMillis(), state = repo.state) }
                delay(1000)
            }
        }
        syncNow()
    }

    fun syncNow() {
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true, syncMessage = "Syncing…") }
            val result = withContext(Dispatchers.IO) { repo.syncNow() }
            repo.state.applyPrediction()
            refreshUi(result.message, false)
            SelahTileService.requestUpdate(getApplication())
        }
    }

    fun startSleep() = mutateAndSync { SleepActions.startSleep(it) }
    fun endSleep() = mutateAndSync { SleepActions.endSleep(it) }
    fun adjustStart(delta: Int) = mutateAndSync { SleepActions.adjustStart(it, delta) }

    fun requestCancel() { _ui.update { it.copy(confirmCancel = true) } }
    fun dismissCancel() { _ui.update { it.copy(confirmCancel = false) } }
    fun confirmCancel() {
        _ui.update { it.copy(confirmCancel = false) }
        mutateAndSync { SleepActions.cancelSleep(it) }
    }

    fun requestDelete(start: Long) { _ui.update { it.copy(pendingDeleteStart = start) } }
    fun dismissDelete() { _ui.update { it.copy(pendingDeleteStart = null) } }
    fun confirmDelete() {
        val start = _ui.value.pendingDeleteStart ?: return
        _ui.update { it.copy(pendingDeleteStart = null) }
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true) }
            val result = withContext(Dispatchers.IO) { repo.deleteAndSync(start) }
            refreshUi(result.message, false)
            SelahTileService.requestUpdate(getApplication())
        }
    }

    fun openSettings() {
        _ui.update { it.copy(showSettings = true, settingsUrl = repo.state.syncUrl) }
    }

    fun closeSettings() { _ui.update { it.copy(showSettings = false) } }

    fun onSettingsUrl(value: String) { _ui.update { it.copy(settingsUrl = value) } }

    fun saveSettings() {
        repo.setSyncUrl(_ui.value.settingsUrl)
        _ui.update { it.copy(showSettings = false) }
        syncNow()
    }

    private fun mutateAndSync(block: (SelahState) -> SelahState) {
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true) }
            val result = withContext(Dispatchers.IO) { repo.mutateAndSync(block) }
            refreshUi(result.message, false)
            SelahTileService.requestUpdate(getApplication())
        }
    }

    private fun refreshUi(message: String? = null, syncing: Boolean = _ui.value.syncing) {
        val state = repo.state
        val status = message ?: if (state.lastSync > 0) TimeFormat.relativeSync(state.lastSync) else "Not synced yet"
        _ui.update {
            it.copy(
                state = state,
                nowMs = System.currentTimeMillis(),
                syncMessage = status,
                syncing = syncing,
                settingsUrl = if (it.showSettings) it.settingsUrl else state.syncUrl
            )
        }
    }

    fun prediction() = NapPredictor.predict(repo.state, _ui.value.nowMs)
}
