package com.selahbug.phone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.selahbug.phone.timer.SleepTimerService
import com.selahbug.phone.ui.SelahPhoneRoot
import com.selahbug.phone.ui.SelahPhoneTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PhoneViewModel by viewModels()
    private val notifyPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* timer still works in-app if denied */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        maybeRequestNotifications()
        setContent {
            val ui by viewModel.ui.collectAsState()
            val dark = ThemePreference.isDark(this, ui.themePref)
            SelahPhoneTheme(darkTheme = dark) {
                SelahPhoneRoot(viewModel)
            }
        }
        handleLaunchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncNow()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val edit = intent?.getBooleanExtra(EXTRA_EDIT_ACTIVE_SLEEP, false) == true ||
            intent?.action == SleepTimerService.ACTION_EDIT
        if (edit) {
            viewModel.openActiveSleepEditor()
            intent?.removeExtra(EXTRA_EDIT_ACTIVE_SLEEP)
            intent?.action = null
        }
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_EDIT_ACTIVE_SLEEP = "edit_active_sleep"
    }
}
