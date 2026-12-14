package com.knowyourbills.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowyourbills.app.ui.screens.AddScreen
import com.knowyourbills.app.ui.screens.BudgetsScreen
import com.knowyourbills.app.ui.screens.HistoryScreen
import com.knowyourbills.app.ui.screens.SetupScreen

enum class Tab(val emoji: String, val label: String) {
    Add("➕", "Add"),
    Budgets("🎯", "Budgets"),
    History("🧾", "History"),
    Setup("⚙️", "Setup"),
}

@Composable
fun KnowYourBillsApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Add) }
    val snackbar = remember { SnackbarHostState() }

    BackHandler(enabled = tab != Tab.Add) { tab = Tab.Add }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.emoji, fontSize = 20.sp) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (state.loaded) {
                when (tab) {
                    Tab.Add -> AddScreen(state, vm)
                    Tab.Budgets -> BudgetsScreen(state, vm)
                    Tab.History -> HistoryScreen(state, vm, snackbar)
                    Tab.Setup -> SetupScreen(state, vm)
                }
            }
        }
    }
}
