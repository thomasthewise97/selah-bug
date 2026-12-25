package com.selahbug.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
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
            SelahPhoneTheme {
                SelahPhoneRoot(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncNow()
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
