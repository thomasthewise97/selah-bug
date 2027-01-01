package com.selahbug.phone

import android.app.Application
import com.selahbug.phone.timer.SleepTimerService
import com.selahbug.shared.SelahRepository

class SelahPhoneApp : Application() {
    lateinit var repository: SelahRepository
        private set
    lateinit var store: PrefsStateStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = PrefsStateStore(this)
        repository = SelahRepository(store, deviceLabel = "Selah Phone")
        val resolved = store.resolveSyncUrl(repository.state.syncUrl)
        if (resolved.isNotBlank() && repository.state.syncUrl != resolved) {
            repository.setSyncUrl(resolved)
        }
        SleepTimerService.syncFromState(this, repository.state.currentSleepStart)
    }

    companion object {
        lateinit var instance: SelahPhoneApp
            private set
    }
}
