package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.domain.Money
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryBadge
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.GlyphBadge
import com.knowyourbills.app.ui.theme.positive
import com.knowyourbills.app.ui.PersonAvatar
import com.knowyourbills.app.ui.PersonDues
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.SectionHead
import com.knowyourbills.app.ui.AppCard
import com.knowyourbills.app.ui.Pill
import com.knowyourbills.app.ui.PeopleArt
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.sheetItem
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.soft
import com.knowyourbills.app.ui.duesText
import com.knowyourbills.app.ui.theme.KnowTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Who owes you, who you owe, and everyone you're square with. Balances cover all months. */
@Composable
fun PeopleScreen(state: UiState, vm: AppViewModel, snackbar: SnackbarHostState, onMenu: () -> Unit = {}) {
    // Hold the id, not the PersonDues, so the dialog shows fresh numbers after a rename/merge.
    var openId by remember { mutableStateOf<Long?>(null) }
    var renaming by remember { mutableStateOf<PersonDues?>(null) }
    var settling by remember { mutableStateOf<PersonDues?>(null) }
    val scope = rememberCoroutineScope()

    PeopleLayout(state, onMenu, onOpen = { openId = it.person.id })

    state.people.firstOrNull { it.person.id == openId }?.let { dues ->
        PersonDialog(
            dues = dues,
            state = state,
            onDismiss = { openId = null },
            onRename = { renaming = dues },
            onSettle = {
                settling = dues
                openId = null // one box at a time: the confirm replaces the person box
            },
        )
    }
    settling?.let { dues ->
        SettleDialog(
            dues = dues,
            monthName = state.month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()),
            onDismiss = { settling = null },
            onConfirm = {
                settling = null
                openId = null
                scope.launch {
                    val txn = vm.settle(dues) ?: return@launch
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = "Settled with ${dues.person.name}",
                        actionLabel = "Undo",
                        // Long (~10 s): settling moves money, so leave time to change your mind.
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) vm.delete(txn)
                }
            },
        )
    }
    renaming?.let { dues ->
        TextDialog(
            title = "Rename ${dues.person.name}",
            initial = dues.person.name,
            label = "Name (same as someone else? they're merged)",
            onDismiss = { renaming = null },
            onSave = { name ->
                vm.renamePerson(dues.person, name)
                renaming = null
                openId = null
            },
        )
    }
}

@Composable
private fun PeopleLayout(state: UiState, onMenu: () -> Unit = {}, onOpen: (PersonDues) -> Unit) {
    val owesYou = state.people.filter { it.balancePaise > 0 }
    val youOwe = state.people.filter { it.balancePaise < 0 }
    val settled = state.people.filter { it.balancePaise == 0L }

    SheetPage(
        title = "People",
        subtitle = "Money lent and borrowed, across all months.",
        onMenu = onMenu,
        art = { PeopleArt() },
    ) {
        if (state.people.isEmpty()) {
            sheetItem {
                EmptyState(
                    "people",
                    "No one here yet",
                    "On Add, log something under Lent or Paid back (Spent), or Debt or Got back (Got money). " +
                        "You'll be asked who it was, and they'll show up here.",
                )
            }
            return@SheetPage
        }
        sheetItem { BalanceCard(state.owedToYouPaise, state.youOwePaise) }
        section("Owe you", "arrowIn", owesYou, onOpen)
        section("You owe", "arrowOut", youOwe, onOpen)
        section("Settled", "checkCircle", settled, onOpen)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    glyph: String,
    people: List<PersonDues>,
    onOpen: (PersonDues) -> Unit,
) {
    if (people.isEmpty()) return
    sheetItem(key = "h$title") { SectionHead(glyph, title, "${people.size} ${if (people.size == 1) "person" else "people"}") }
    people.forEach { p -> sheetItem(key = p.person.id) { Box(Modifier.padding(bottom = 10.dp)) { PersonRow(p) { onOpen(p) } } } }
}

/**
 * Both sides of the ledger in one card, like a seesaw: owed to you on the left (green), what you
 * owe on the right (orange), and a bar between that leans toward the bigger side.
 */
@Composable
private fun BalanceCard(owed: Long, owe: Long) {
    val colors = MaterialTheme.colorScheme
    val total = (owed + owe).coerceAtLeast(1)
    AppCard(spacing = 14.dp) {
        Row {
            TotalSide("Owed to you", "arrowIn", owed, colors.positive, Alignment.Start, Modifier.weight(1f))
            TotalSide("You owe", "arrowOut", owe, colors.secondary, Alignment.End, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(colors.surfaceContainerHigh)) {
            if (owed > 0) Box(Modifier.weight(owed.toFloat() / total).fillMaxHeight().background(colors.positive))
            if (owed > 0 && owe > 0) Spacer(Modifier.width(3.dp))
            if (owe > 0) Box(Modifier.weight(owe.toFloat() / total).fillMaxHeight().background(colors.secondary))
        }
        val net = owed - owe
        Pill(
            when {
                net > 0 -> "Net: ${Money.format(net)} coming back to you"
                net < 0 -> "Net: you owe ${Money.format(-net)}"
                else -> "All square with everyone"
            },
            if (net >= 0) colors.positive else colors.secondary,
            glyph = if (net == 0L) "checkCircle" else "scale",
        )
    }
}

@Composable
private fun TotalSide(label: String, glyph: String, paise: Long, accent: Color, align: Alignment.Horizontal, modifier: Modifier) {
    Column(modifier, horizontalAlignment = align) {
        GlyphBadge(glyph, tint = accent, size = 38.dp)
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Money.format(paise), style = MaterialTheme.typography.headlineSmall, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, color = if (paise == 0L) MaterialTheme.colorScheme.onSurface else accent)
    }
}

@Composable
private fun PersonRow(dues: PersonDues, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLowest, modifier = Modifier.soft(MaterialTheme.shapes.medium, 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(dues.person.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(dues.person.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${dues.entries.size} ${if (dues.entries.size == 1) "entry" else "entries"} · last ${formatDate(dues.lastActivity)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Money.format(kotlin.math.abs(dues.balancePaise)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = balanceColor(dues.balancePaise),
                )
                Text(
                    when {
                        dues.balancePaise > 0 -> "owes you"
                        dues.balancePaise < 0 -> "you owe"
                        else -> "settled"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** One person's balance and every entry with them, newest first. */
@Composable
private fun PersonDialog(dues: PersonDues, state: UiState, onDismiss: () -> Unit, onRename: () -> Unit, onSettle: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { PersonAvatar(dues.person.name, size = 48.dp) },
        title = { Text(dues.person.name) },
        text = {
            Column {
                Text(
                    duesText(dues.balancePaise).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    color = balanceColor(dues.balancePaise),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
                // One tap to square up, with a confirm step after it.
                if (dues.balancePaise != 0L) {
                    FilledTonalButton(onClick = onSettle, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Glyph("check", size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Settled")
                    }
                }
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    dues.entries.forEach { t ->
                        val c = state.categoryById[t.categoryId]
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            CategoryBadge(c, size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c?.name ?: "Unknown", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    formatDate(t.timestamp) + (t.note?.let { " · $it" } ?: "") + (if (t.skipped) " · skipped" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(Money.format(t.amountPaise), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Text(
                    "To fix an entry, edit it from History.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = onRename) { Text("Rename") } },
    )
}

/**
 * "Settle with Riya?": says exactly what will happen to your money before it does.
 * They owe you: their payment comes in. You owe them: your payment goes out.
 */
@Composable
private fun SettleDialog(dues: PersonDues, monthName: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val name = dues.person.name
    val amount = Money.format(kotlin.math.abs(dues.balancePaise))
    val theyOwe = dues.balancePaise > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { GlyphBadge("people", tint = MaterialTheme.colorScheme.primary, size = 52.dp) },
        title = { Text("Settle with $name?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (theyOwe) "$name paid you back $amount." else "You paid $name back $amount.",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (theyOwe) "$amount is added to your $monthName money (logged as Got back)."
                    else "$amount comes out of your $monthName money (logged as Paid back), and the debt is cleared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "$name will show as settled. You can undo right after.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("Yes, settled") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun balanceColor(balancePaise: Long): Color = when {
    balancePaise > 0 -> MaterialTheme.colorScheme.positive
    balancePaise < 0 -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun formatDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(shortDate)

// ---------------------------------------------------------------------------------------------
// Previews: open this file and click "Split" to see the screen with sample people.
// ---------------------------------------------------------------------------------------------

@Preview(name = "People", showBackground = true, widthDp = 400, heightDp = 760)
@Composable
private fun PeoplePreview() {
    KnowTheme { Surface(color = MaterialTheme.colorScheme.background) { PeopleLayout(PreviewData.state) {} } }
}

@Preview(name = "People: empty", showBackground = true, widthDp = 400, heightDp = 500)
@Composable
private fun PeopleEmptyPreview() {
    KnowTheme { Surface(color = MaterialTheme.colorScheme.background) { PeopleLayout(PreviewData.firstRunState) {} } }
}
