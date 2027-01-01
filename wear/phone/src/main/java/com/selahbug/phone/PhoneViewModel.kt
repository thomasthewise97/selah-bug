package com.selahbug.phone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.selahbug.phone.timer.SleepTimerService
import com.selahbug.phone.update.AppUpdater
import com.selahbug.phone.update.UpdateCheckResult
import com.selahbug.shared.NapPredictor
import com.selahbug.shared.SelahState
import com.selahbug.shared.SleepActions
import com.selahbug.shared.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhoneUiState(
    val state: SelahState = SelahState(),
    val nowMs: Long = System.currentTimeMillis(),
    val syncMessage: String = "Not synced yet",
    val syncing: Boolean = false,
    val tab: String = "home",
    val confirmCancel: Boolean = false,
    val pendingDeleteStart: Long? = null,
    val editingStart: Long? = null,
    val showStartEditor: Boolean = false,
    val showActiveEditor: Boolean = false,
    val updateAvailable: Boolean = false,
    val updateVersion: String = "",
    val updateMessage: String = "",
    val updateDismissed: Boolean = false,
    val checkingUpdate: Boolean = false,
    val downloadProgress: Float? = null,
    val pendingApkUrl: String = "",
    val themePref: String = ThemePreference.SYSTEM
)

class PhoneViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as SelahPhoneApp).repository
    private val updater = AppUpdater(app)
    private val _ui = MutableStateFlow(PhoneUiState(state = repo.state, themePref = ThemePreference.load(app)))
    val ui: StateFlow<PhoneUiState> = _ui

    init {
        viewModelScope.launch {
            while (isActive) {
                _ui.update { it.copy(nowMs = System.currentTimeMillis(), state = repo.state) }
                delay(1000)
            }
        }
        syncNow()
        checkForUpdates(force = false)
    }

    fun setTab(tab: String) { _ui.update { it.copy(tab = tab) } }

    fun setThemePreference(pref: String) {
        ThemePreference.save(getApplication(), pref)
        _ui.update { it.copy(themePref = ThemePreference.load(getApplication())) }
        SleepTimerService.syncFromState(getApplication(), repo.state.currentSleepStart)
    }

    fun syncNow() {
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true, syncMessage = "Syncing…") }
            val result = withContext(Dispatchers.IO) { repo.syncNow() }
            repo.state.applyPrediction()
            afterMutation(result.message)
        }
    }

    fun startSleep() = mutate { SleepActions.startSleep(it) }
    fun endSleep() = mutate { SleepActions.endSleep(it) }
    fun adjustStart(delta: Int) = mutate { SleepActions.adjustStart(it, delta) }
    fun setStart(ts: Long) = mutate { SleepActions.setStart(it, ts) }
    fun toggleStartEditor() { _ui.update { it.copy(showStartEditor = !it.showStartEditor) } }

    fun requestCancel() { _ui.update { it.copy(confirmCancel = true) } }
    fun dismissCancel() { _ui.update { it.copy(confirmCancel = false) } }
    fun confirmCancel() {
        _ui.update { it.copy(confirmCancel = false, showStartEditor = false) }
        mutate { SleepActions.cancelSleep(it) }
    }

    fun requestDelete(start: Long) { _ui.update { it.copy(pendingDeleteStart = start) } }
    fun dismissDelete() { _ui.update { it.copy(pendingDeleteStart = null) } }
    fun confirmDelete() {
        val start = _ui.value.pendingDeleteStart ?: return
        _ui.update { it.copy(pendingDeleteStart = null) }
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true) }
            val result = withContext(Dispatchers.IO) { repo.deleteAndSync(start) }
            afterMutation(result.message)
        }
    }

    fun beginEdit(start: Long) { _ui.update { it.copy(editingStart = start) } }
    fun dismissEdit() { _ui.update { it.copy(editingStart = null) } }
    fun saveEdit(originalStart: Long, newStart: Long, newEnd: Long) {
        _ui.update { it.copy(editingStart = null) }
        mutate { SleepActions.editSleep(it, originalStart, newStart, newEnd) }
    }

    fun openActiveSleepEditor() {
        if (repo.state.currentSleepStart != null) {
            _ui.update { it.copy(tab = "home", showActiveEditor = true, state = repo.state) }
        }
    }

    fun dismissActiveEditor() { _ui.update { it.copy(showActiveEditor = false) } }

    fun saveActiveEdit(newStart: Long, type: String, notes: String) {
        _ui.update { it.copy(showActiveEditor = false) }
        mutate { SleepActions.editActiveSleep(it, newStart, type, notes) }
    }

    fun saveSettings(
        name: String,
        birthdate: String,
        wakeMode: String,
        manualWake: Int?,
        notifyLead: Int,
        syncUrl: String
    ) {
        viewModelScope.launch {
            repo.updateSettings { s ->
                s.name = name.ifBlank { "Selah" }
                s.birthdate = birthdate
                if (wakeMode == "manual" && (manualWake ?: 0) > 0) {
                    s.wakeWindowMode = "manual"
                    s.manualWakeWindow = manualWake
                } else {
                    s.wakeWindowMode = "auto"
                }
                if (notifyLead > 0) s.notifyLeadMin = notifyLead
                s.syncUrl = syncUrl.trim()
            }
            _ui.update { it.copy(tab = "home") }
            syncNow()
        }
    }

    fun prediction() = NapPredictor.predict(repo.state, _ui.value.nowMs)

    fun checkForUpdates(force: Boolean) {
        if (!force && !updater.shouldAutoCheck()) return
        viewModelScope.launch {
            _ui.update { it.copy(checkingUpdate = true, updateMessage = if (force) "Checking…" else it.updateMessage) }
            val result = withContext(Dispatchers.IO) { updater.checkLatest() }
            updater.markChecked()
            _ui.update {
                it.copy(
                    checkingUpdate = false,
                    updateAvailable = result.status == UpdateCheckResult.Status.AVAILABLE,
                    updateVersion = result.remoteVersion,
                    pendingApkUrl = result.apkUrl,
                    updateMessage = result.message,
                    updateDismissed = if (result.status == UpdateCheckResult.Status.AVAILABLE) false else it.updateDismissed
                )
            }
        }
    }

    fun dismissUpdateBanner() { _ui.update { it.copy(updateDismissed = true) } }

    fun updater(): AppUpdater = updater

    fun setDownloadProgress(value: Float?) { _ui.update { it.copy(downloadProgress = value) } }

    fun setUpdateMessage(message: String) { _ui.update { it.copy(updateMessage = message) } }

    private fun mutate(block: (SelahState) -> SelahState) {
        viewModelScope.launch {
            _ui.update { it.copy(syncing = true) }
            val result = withContext(Dispatchers.IO) { repo.mutateAndSync(block) }
            afterMutation(result.message)
        }
    }

    private fun afterMutation(message: String) {
        val state = repo.state
        SleepTimerService.syncFromState(getApplication(), state.currentSleepStart)
        _ui.update {
            it.copy(
                state = state,
                nowMs = System.currentTimeMillis(),
                syncMessage = message.ifBlank { TimeFormat.relativeSync(state.lastSync) },
                syncing = false
            )
        }
    }
}
