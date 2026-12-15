package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.printer.LabelPrinterViewModel
import com.example.ui.MainScreen
import com.example.ui.theme.InNhanUsbTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LabelPrinterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.usbPrinterManager.refreshDevices()
        setContent {
            InNhanUsbTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.usbPrinterManager.refreshDevices()
    }
}
