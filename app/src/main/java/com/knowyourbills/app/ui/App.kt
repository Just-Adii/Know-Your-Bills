package com.knowyourbills.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knowyourbills.app.ui.screens.AddScreen
import com.knowyourbills.app.ui.screens.BudgetsScreen
import com.knowyourbills.app.ui.screens.HistoryScreen
import com.knowyourbills.app.ui.screens.PeopleScreen
import com.knowyourbills.app.ui.screens.ProfileScreen
import com.knowyourbills.app.ui.screens.ReportScreen
import com.knowyourbills.app.ui.screens.SetupScreen
import com.knowyourbills.app.ui.screens.initials
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

/**
 * Every screen in the app. The first five sit in the bottom bar; Profile and Settings are
 * reached from the side drawer (the ☰ "hamburger" menu).
 */
enum class Dest(val emoji: String, val label: String, val title: String, val inBottomBar: Boolean = true) {
    Add("➕", "Add", "Add"),
    Budgets("🎯", "Budgets", "Budgets"),
    History("🧾", "History", "History"),
    People("🤝", "People", "People"),
    Report("📊", "Report", "Performance"),
    Profile("👤", "Profile", "Profile", inBottomBar = false),
    Settings("⚙️", "Settings", "Settings", inBottomBar = false),
}

@Composable
fun KnowYourBillsApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val name by vm.profileName.collectAsStateWithLifecycle()
    var dest by rememberSaveable { mutableStateOf(Dest.Add) }
    val snackbar = remember { SnackbarHostState() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun go(to: Dest) {
        dest = to
        scope.launch { drawer.close() }
    }
    val openMenu: () -> Unit = { scope.launch { drawer.open() } }

    // Back: close the drawer first, then return to Add.
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
    BackHandler(enabled = !drawer.isOpen && dest != Dest.Add) { dest = Dest.Add }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            AppDrawer(
                name = name,
                since = history.firstMonth?.let { "Tracking since ${it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${it.year}" },
                current = dest,
                onGo = ::go,
            )
        },
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Dest.entries.filter { it.inBottomBar }.forEach { t ->
                        NavigationBarItem(
                            selected = dest == t,
                            onClick = { dest = t },
                            icon = { Text(t.emoji, fontSize = 20.sp) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                // Add draws its own top bar (titled with the month, plus auto-cuts due).
                if (dest != Dest.Add) TopBar(dest.title, openMenu)
                Box(Modifier.weight(1f)) {
                    if (state.loaded) {
                        when (dest) {
                            Dest.Add -> AddScreen(state, vm, onOpenPeople = { dest = Dest.People }, onMenu = openMenu)
                            Dest.Budgets -> BudgetsScreen(state, vm, onOpenPeople = { dest = Dest.People })
                            Dest.History -> HistoryScreen(state, vm, snackbar)
                            Dest.People -> PeopleScreen(state, vm)
                            Dest.Report -> ReportScreen(state, history)
                            Dest.Profile -> ProfileScreen(state, history, name, vm::setProfileName, onOpenReport = { dest = Dest.Report })
                            Dest.Settings -> SetupScreen(state, vm)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The side drawer. You at the top (tap for your Profile), then your own pages, and Settings
 * at the very bottom, where it's out of the way but always in the same place.
 */
@Composable
private fun AppDrawer(name: String, since: String?, current: Dest, onGo: (Dest) -> Unit) {
    val colors = MaterialTheme.colorScheme
    ModalDrawerSheet(drawerContainerColor = colors.surfaceContainerLow, modifier = Modifier.width(300.dp)) {
        Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp)) {
            // Profile header.
            Surface(
                onClick = { onGo(Dest.Profile) },
                shape = MaterialTheme.shapes.large,
                color = colors.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                        Text(initials(name), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            name.ifBlank { "Add your name" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                        )
                        Text(
                            since ?: "View your profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                    }
                }
            }

            Text(
                "YOU",
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 1.5.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp),
            )
            DrawerItem(Dest.Profile, "My profile", current, onGo)
            DrawerItem(Dest.Report, "Performance", current, onGo)
            DrawerItem(Dest.People, "People & debts", current, onGo)
            DrawerItem(Dest.History, "All entries", current, onGo)

            Spacer(Modifier.weight(1f))
            HorizontalDivider(color = colors.outlineVariant)
            DrawerItem(Dest.Settings, "Settings", current, onGo, Modifier.padding(vertical = 12.dp))
        }
    }
}

@Composable
private fun DrawerItem(dest: Dest, label: String, current: Dest, onGo: (Dest) -> Unit, modifier: Modifier = Modifier) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Text(dest.emoji, fontSize = 18.sp) },
        selected = current == dest,
        onClick = { onGo(dest) },
        modifier = modifier,
    )
}
