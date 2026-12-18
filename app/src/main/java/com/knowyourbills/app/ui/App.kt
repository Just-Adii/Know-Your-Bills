package com.knowyourbills.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.knowyourbills.app.ui.theme.heroBrush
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
 * reached from the side drawer (the menu button, top-left).
 */
enum class Dest(val glyph: String, val label: String, val title: String, val inBottomBar: Boolean = true) {
    Add("add", "Add", "Add"),
    Budgets("budgets", "Budgets", "Budgets"),
    History("history", "History", "History"),
    People("people", "People", "People"),
    Report("report", "Report", "Performance"),
    Profile("profile", "Profile", "Profile", inBottomBar = false),
    Settings("settings", "Settings", "Settings", inBottomBar = false),
}

@Composable
fun KnowYourBillsApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val name by vm.profileName.collectAsStateWithLifecycle()
    val dark by vm.darkMode.collectAsStateWithLifecycle()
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
                dark = dark,
                onDark = vm::setDarkMode,
            )
        },
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { BottomBar(dest, onGo = { dest = it }) },
        ) { padding ->
            // Every page but Add draws its violet header up behind the status bar, so only the
            // bottom padding is applied for them; Add starts below the status bar.
            val top = if (dest == Dest.Add) Modifier.statusBarsPadding() else Modifier
            Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()).then(top)) {
                Box(Modifier.weight(1f)) {
                    if (state.loaded) {
                        when (dest) {
                            Dest.Add -> AddScreen(state, vm, onOpenPeople = { dest = Dest.People }, onMenu = openMenu)
                            Dest.Budgets -> BudgetsScreen(state, vm, onOpenPeople = { dest = Dest.People }, onMenu = openMenu)
                            Dest.History -> HistoryScreen(state, history, vm, snackbar, onMenu = openMenu, onAdd = { dest = Dest.Add })
                            Dest.People -> PeopleScreen(state, vm, snackbar, onMenu = openMenu)
                            Dest.Report -> ReportScreen(state, history, onMenu = openMenu, onAdd = { dest = Dest.Add })
                            Dest.Profile -> ProfileScreen(state, history, name, vm::setProfileName, onOpenReport = { dest = Dest.Report }, onMenu = openMenu)
                            Dest.Settings -> SetupScreen(state, vm, onMenu = openMenu)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The bottom bar: five glyphs. The current one sits in a violet pill with its name; the others
 * are quiet. 64dp tall (the stock bar is 80dp): the Add screen needs every pixel.
 */
@Composable
private fun BottomBar(current: Dest, onGo: (Dest) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainerLowest) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Dest.entries.filter { it.inBottomBar }.forEach { d ->
                val on = d == current
                val pill by animateColorAsState(if (on) colors.primary else Color.Transparent, label = "pill")
                val ink by animateColorAsState(if (on) colors.onPrimary else colors.onSurfaceVariant, label = "ink")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onGo(d) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 52.dp, height = 30.dp).clip(CircleShape).background(pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(d.glyph, tint = ink, size = 21.dp)
                    }
                    Text(
                        d.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * The side drawer. You at the top (tap for your Profile), then your own pages, then dark mode
 * and Settings at the very bottom, where they're out of the way but always in the same place.
 */
@Composable
private fun AppDrawer(
    name: String,
    since: String?,
    current: Dest,
    onGo: (Dest) -> Unit,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalDrawerSheet(drawerContainerColor = colors.surfaceContainerLowest, modifier = Modifier.width(300.dp)) {
        Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp)) {
            // Profile header on the violet hero gradient.
            Surface(
                onClick = { onGo(Dest.Profile) },
                shape = MaterialTheme.shapes.large,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Row(
                    Modifier.background(colors.heroBrush).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (name.isBlank()) Glyph("profile", tint = Color.White, size = 26.dp)
                        else Text(initials(name), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            name.ifBlank { "Add your name" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            since ?: "View your profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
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
            NavigationDrawerItem(
                label = { Text("Dark mode") },
                icon = { Glyph("moon", size = 20.dp) },
                selected = false,
                onClick = { onDark(!dark) },
                badge = { Switch(checked = dark, onCheckedChange = onDark) },
            )
            HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
            DrawerItem(Dest.Settings, "Settings", current, onGo, Modifier.padding(bottom = 12.dp))
        }
    }
}

@Composable
private fun DrawerItem(dest: Dest, label: String, current: Dest, onGo: (Dest) -> Unit, modifier: Modifier = Modifier) {
    NavigationDrawerItem(
        label = { Text(label, fontWeight = if (current == dest) FontWeight.SemiBold else null) },
        icon = { Glyph(dest.glyph, size = 20.dp) },
        selected = current == dest,
        onClick = { onGo(dest) },
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = modifier,
    )
}
