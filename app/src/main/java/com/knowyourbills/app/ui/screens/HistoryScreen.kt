package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryPicker
import com.knowyourbills.app.ui.EmojiBadge
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.MoneyField
import com.knowyourbills.app.ui.PersonChooser
import com.knowyourbills.app.ui.UiState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM")
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a")

@Composable
fun HistoryScreen(state: UiState, vm: AppViewModel, snackbar: SnackbarHostState) {
    var selected by remember { mutableStateOf<Txn?>(null) }
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }

    if (state.txns.isEmpty()) {
        EmptyState("🌱", "Nothing logged this month yet", "Head to ➕ Add. It takes two taps.")
        return
    }

    val groups = remember(state.txns) {
        state.txns.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
    }
    val monthName = state.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())

    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        item {
            Text("$monthName ${state.month.year}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "${state.txns.size} ${if (state.txns.size == 1) "entry" else "entries"} · tap one to edit, skip or delete",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groups.forEach { (date, list) ->
            val spentThatDay = list.filter { !it.skipped && state.categoryById[it.categoryId]?.isIncome != true }
                .sumOf { it.amountPaise }
            item(key = "d$date") { DayHeader(date, spentThatDay) }
            items(list, key = { it.id }) { t -> TxnRow(t, state, zone) { selected = t } }
        }
    }

    selected?.let { txn ->
        TxnDialog(
            txn = txn,
            state = state,
            onDismiss = { selected = null },
            onSave = { updated, alsoRule, personName ->
                vm.updateTxn(updated, alsoRule, personName)
                selected = null
            },
            onSkip = { skip ->
                vm.setSkipped(txn, skip)
                selected = null
            },
            onDelete = {
                selected = null
                vm.delete(txn)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = "Deleted ${Money.format(txn.amountPaise)}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) vm.restore(txn)
                }
            },
        )
    }
}

@Composable
private fun DayHeader(date: LocalDate, totalPaise: Long) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(dayFormat)
    }
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(
            Money.format(totalPaise),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TxnRow(txn: Txn, state: UiState, zone: ZoneId, onClick: () -> Unit) {
    val category = state.categoryById[txn.categoryId]
    val time = Instant.ofEpochMilli(txn.timestamp).atZone(zone).format(timeFormat)
    val subtitle = buildString {
        if (txn.recurringId != null) append(if (txn.skipped) "⏭ skipped · " else "🔁 auto-cut · ")
        txn.personId?.let { state.personById[it] }?.let { append("👤 ${it.name} · ") }
        append(txn.note ?: time)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .alpha(if (txn.skipped) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(category?.emoji ?: "❔", category?.colorIndex ?: 0)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category?.name ?: "Unknown", style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val moneyIn = category?.isIncome == true
        Text(
            (if (moneyIn) "+" else "−") + Money.format(txn.amountPaise),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (moneyIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (txn.skipped) TextDecoration.LineThrough else null,
        )
    }
}

@Composable
private fun TxnDialog(
    txn: Txn,
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (Txn, alsoRule: Boolean, personName: String?) -> Unit,
    onSkip: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var amount by remember { mutableStateOf(Money.toInput(txn.amountPaise)) }
    var note by remember { mutableStateOf(txn.note.orEmpty()) }
    var categoryId by remember { mutableLongStateOf(txn.categoryId) }
    var alsoRule by remember { mutableStateOf(false) }
    var personName by remember { mutableStateOf(txn.personId?.let { state.personById[it]?.name }.orEmpty()) }
    // Only categories like Lent / Got back ask for a person.
    val flow = state.categoryById[categoryId]?.personFlow
    val isAutoCut = txn.recurringId != null
    val ruleStillExists = state.rules.any { it.id == txn.recurringId }
    val parsed = Money.parse(amount)
    // Keep the entry's own category selectable even if it was since deleted. Both kinds are
    // offered, so an entry logged under the wrong side (Spent vs Got money) can be moved over.
    val own = state.categoryById[txn.categoryId]
    val spendChoices = state.expenseCategories.let { if (own != null && !own.isIncome && own !in it) it + own else it }
    val inChoices = state.incomeSources.let { if (own != null && own.isIncome && own !in it) it + own else it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAutoCut) "🔁 Auto-cut" else "Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isAutoCut) {
                    Text(
                        if (txn.skipped) "Skipped this month, so it isn't counted."
                        else "Didn't pay this one this month? Skip it and the money comes back to your balance.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = { onSkip(!txn.skipped) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (txn.skipped) "Count it again" else "⏭  Skip this month")
                    }
                }
                MoneyField(amount, { amount = it }, "Amount")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(80) },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("− Spent", style = MaterialTheme.typography.labelLarge)
                CategoryPicker(spendChoices, categoryId) { categoryId = it }
                Text("+ Got money", style = MaterialTheme.typography.labelLarge)
                CategoryPicker(inChoices, categoryId) { categoryId = it }
                if (flow != null) {
                    Text("Who with?", style = MaterialTheme.typography.labelLarge)
                    PersonChooser(personName, { personName = it }, state.peopleFor(flow))
                }
                if (isAutoCut && ruleStillExists) {
                    Row(
                        Modifier.fillMaxWidth().clickable { alsoRule = !alsoRule },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = alsoRule, onCheckedChange = { alsoRule = it })
                        Text("Use this amount for future months too", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null,
                onClick = {
                    onSave(
                        txn.copy(amountPaise = parsed ?: txn.amountPaise, note = note.trim().ifEmpty { null }, categoryId = categoryId),
                        alsoRule,
                        // Moved to a normal category like Food? Then it's no longer about anyone.
                        personName.takeIf { flow != null },
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                // Auto-cuts are skipped rather than deleted, so they aren't re-created.
                if (!isAutoCut) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
