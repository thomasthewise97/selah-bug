package com.selahbug.phone

import android.app.Application
import com.selahbug.shared.SelahRepository
import com.selahbug.phone.timer.SleepTimerService

class SelahPhoneApp : Application() {
    lateinit var repository: SelahRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = SelahRepository(PrefsStateStore(this), deviceLabel = "Selah Phone")
        if (repository.state.syncUrl.isBlank() && BuildConfig.DEFAULT_SYNC_URL.isNotBlank()) {
            repository.setSyncUrl(BuildConfig.DEFAULT_SYNC_URL)
        }
        SleepTimerService.syncFromState(this, repository.state.currentSleepStart)
    }

    companion object {
        lateinit var instance: SelahPhoneApp
            private set
    }
}
