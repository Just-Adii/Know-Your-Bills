package com.knowyourbills.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.knowyourbills.app.ui.theme.KnowTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KnowTheme { KnowYourBillsApp(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }
}
