package com.selahbug.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.selahbug.wear.ui.SelahWearApp
import com.selahbug.wear.ui.SelahWearTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SelahViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SelahWearTheme {
                SelahWearApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncNow()
    }
}
