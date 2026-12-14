package com.payyourbills.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.payyourbills.app.ui.theme.PayTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PayTheme { PayYourBillsApp(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }
}
