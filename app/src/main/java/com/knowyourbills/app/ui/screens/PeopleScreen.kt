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
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.PersonAvatar
import com.knowyourbills.app.ui.PersonDues
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.SectionTitle
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.duesText
import com.knowyourbills.app.ui.theme.KnowTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Who owes you, who you owe, and everyone you're square with. Balances cover all months. */
@Composable
fun PeopleScreen(state: UiState, vm: AppViewModel) {
    // Hold the id, not the PersonDues, so the dialog shows fresh numbers after a rename/merge.
    var openId by remember { mutableStateOf<Long?>(null) }
    var renaming by remember { mutableStateOf<PersonDues?>(null) }

    PeopleLayout(state, onOpen = { openId = it.person.id })

    state.people.firstOrNull { it.person.id == openId }?.let { dues ->
        PersonDialog(
            dues = dues,
            state = state,
            onDismiss = { openId = null },
            onRename = { renaming = dues },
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
private fun PeopleLayout(state: UiState, onOpen: (PersonDues) -> Unit) {
    if (state.people.isEmpty()) {
        EmptyState(
            "🤝",
            "No one here yet",
            "On ➕ Add, log something under Lent or Paid back (Spent), or Debt or Got back (+ Got money). " +
                "You'll be asked who it was, and they'll show up here.",
        )
        return
    }
    val owesYou = state.people.filter { it.balancePaise > 0 }
    val youOwe = state.people.filter { it.balancePaise < 0 }
    val settled = state.people.filter { it.balancePaise == 0L }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                "Money lent and borrowed, across all months. Tap someone for their history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TotalCard("Owed to you", state.owedToYouPaise, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                TotalCard("You owe", state.youOwePaise, MaterialTheme.colorScheme.error, Modifier.weight(1f))
            }
        }
        section("Owe you", owesYou, onOpen)
        section("You owe", youOwe, onOpen)
        section("Settled", settled, onOpen)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    people: List<PersonDues>,
    onOpen: (PersonDues) -> Unit,
) {
    if (people.isEmpty()) return
    item(key = "h$title") { SectionTitle(title) }
    items(people, key = { it.person.id }) { PersonRow(it) { onOpen(it) } }
}

@Composable
private fun TotalCard(label: String, paise: Long, accent: Color, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Money.format(paise),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (paise == 0L) MaterialTheme.colorScheme.onSurface else accent,
            )
        }
    }
}

@Composable
private fun PersonRow(dues: PersonDues, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLowest) {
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
                        else -> "settled ✓"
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
private fun PersonDialog(dues: PersonDues, state: UiState, onDismiss: () -> Unit, onRename: () -> Unit) {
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
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    dues.entries.forEach { t ->
                        val c = state.categoryById[t.categoryId]
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${c?.emoji ?: "❔"} ${c?.name ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium)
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
                    "To fix an entry, edit it from 🧾 History.",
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

@Composable
private fun balanceColor(balancePaise: Long): Color = when {
    balancePaise > 0 -> MaterialTheme.colorScheme.primary
    balancePaise < 0 -> MaterialTheme.colorScheme.error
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
