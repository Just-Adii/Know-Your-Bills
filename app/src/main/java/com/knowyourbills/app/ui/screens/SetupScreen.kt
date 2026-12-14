package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.RecurringRule
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.domain.RecurringSchedule
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryPicker
import com.knowyourbills.app.ui.EmojiBadge
import com.knowyourbills.app.ui.MoneyField
import com.knowyourbills.app.ui.SectionTitle
import com.knowyourbills.app.ui.SettingRow
import com.knowyourbills.app.ui.UiState
import java.time.LocalDate
import java.time.YearMonth

private val emojiSuggestions = listOf(
    "🍔", "☕", "🍕", "🎉", "🍻", "🚕", "⛽", "🛍️", "🧾", "🏠", "📱", "📈",
    "🤝", "💳", "💊", "🎮", "🎬", "📚", "✈️", "🎁", "💪", "🐶", "👕", "✨",
)

private sealed interface Editing {
    data object Income : Editing
    data class CategoryEdit(val category: Category?) : Editing
    data class RuleEdit(val rule: RecurringRule?) : Editing
}

@Composable
fun SetupScreen(state: UiState, vm: AppViewModel) {
    var editing by remember { mutableStateOf<Editing?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SectionTitle("Monthly money") }
        item {
            SettingRow(
                leading = { EmojiBadge("💰", 5) },
                title = "Income this month",
                subtitle = if (state.incomePaise > 0) Money.format(state.incomePaise) + " · carries over each month" else "Not set yet",
                onClick = { editing = Editing.Income },
            )
        }

        item { SectionTitle("Auto-cuts", "SIPs, rent, subscriptions: taken out automatically on their day") }
        items(state.rules, key = { "r${it.id}" }) { rule ->
            val c = state.categoryById[rule.categoryId]
            SettingRow(
                leading = { EmojiBadge(c?.emoji ?: "🔁", c?.colorIndex ?: 0) },
                title = rule.name,
                subtitle = "${Money.format(rule.amountPaise)} · every month on day ${rule.dayOfMonth}" +
                    if (!rule.active) " · paused" else "",
                onClick = { editing = Editing.RuleEdit(rule) },
                trailing = { Switch(checked = rule.active, onCheckedChange = { vm.setRuleActive(rule, it) }) },
            )
        }
        item {
            OutlinedButton(onClick = { editing = Editing.RuleEdit(null) }, modifier = Modifier.fillMaxWidth()) {
                Text("+ Add auto-cut")
            }
        }

        item { SectionTitle("Categories", "Tap one to rename it, change its emoji or set a limit") }
        items(state.activeCategories, key = { "c${it.id}" }) { c ->
            SettingRow(
                leading = { EmojiBadge(c.emoji, c.colorIndex) },
                title = c.name,
                subtitle = c.monthlyLimitPaise?.let { "Limit ${Money.format(it)} / month" } ?: "No limit",
                onClick = { editing = Editing.CategoryEdit(c) },
            )
        }
        item {
            OutlinedButton(onClick = { editing = Editing.CategoryEdit(null) }, modifier = Modifier.fillMaxWidth()) {
                Text("+ Add category")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    when (val e = editing) {
        null -> Unit
        Editing.Income -> AmountDialog(
            title = "Income this month",
            message = "What you have to spend this month. It carries over to next month automatically.",
            initialPaise = state.incomePaise.takeIf { it > 0 },
            onDismiss = { editing = null },
            onSave = { paise ->
                paise?.let { vm.setIncome(it) }
                editing = null
            },
        )
        is Editing.CategoryEdit -> CategoryDialog(
            initial = e.category,
            nextColorIndex = state.categoryById.size,
            onDismiss = { editing = null },
            onSave = {
                vm.saveCategory(it)
                editing = null
            },
        )
        is Editing.RuleEdit -> RuleDialog(
            initial = e.rule,
            state = state,
            onDismiss = { editing = null },
            onSave = {
                vm.saveRule(it)
                editing = null
            },
            onDelete = {
                e.rule?.let { vm.deleteRule(it) }
                editing = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    initial: Category?,
    nextColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
) {
    var emoji by remember { mutableStateOf(initial?.emoji ?: "✨") }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var limit by remember { mutableStateOf(initial?.monthlyLimitPaise?.let(Money::toInput).orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Edit category") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(8) },
                        label = { Text("Emoji") },
                        singleLine = true,
                        modifier = Modifier.width(90.dp),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(24) },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. Lent to Rahul") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                FlowRow {
                    emojiSuggestions.forEach { e ->
                        TextButton(onClick = { emoji = e }, contentPadding = PaddingValues(4.dp), modifier = Modifier.size(44.dp)) {
                            Text(e, fontSize = 20.sp)
                        }
                    }
                }
                MoneyField(limit, { limit = it }, "Monthly limit (optional)", placeholder = "No limit")
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val base = initial ?: Category(name = "", emoji = "", colorIndex = nextColorIndex)
                    onSave(
                        base.copy(
                            name = name.trim(),
                            emoji = emoji.trim().ifEmpty { "✨" },
                            monthlyLimitPaise = Money.parse(limit),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = {
                        if (confirmDelete) onSave(initial.copy(archived = true)) else confirmDelete = true
                    }) {
                        Text(if (confirmDelete) "Tap again to delete" else "Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun RuleDialog(
    initial: RecurringRule?,
    state: UiState,
    onDismiss: () -> Unit,
    onSave: (RecurringRule) -> Unit,
    onDelete: () -> Unit,
) {
    val defaultCategory = state.activeCategories.firstOrNull { it.name.contains("SIP", ignoreCase = true) }
        ?: state.activeCategories.firstOrNull()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var amount by remember { mutableStateOf(initial?.amountPaise?.let(Money::toInput).orEmpty()) }
    var day by remember { mutableStateOf(initial?.dayOfMonth?.toString() ?: LocalDate.now().dayOfMonth.toString()) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: defaultCategory?.id) }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsedAmount = Money.parse(amount)
    val parsedDay = day.toIntOrNull()?.takeIf { it in 1..31 }
    val valid = name.isNotBlank() && parsedAmount != null && parsedDay != null && categoryId != null
    val cutsNow = initial == null && parsedDay != null && RecurringSchedule.isDue(parsedDay, LocalDate.now())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New auto-cut" else "Edit auto-cut") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Nifty 50 SIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                MoneyField(amount, { amount = it }, "Amount every month")
                OutlinedTextField(
                    value = day,
                    onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) day = v },
                    label = { Text("Day of month (1–31)") },
                    supportingText = { Text("31 means the last day in shorter months") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                CategoryPicker(state.activeCategories, categoryId) { categoryId = it }
                if (cutsNow) {
                    Text(
                        "Day $parsedDay has already come this month, so it'll be cut right away. " +
                            "Not paid yet? Skip it from History.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val base = initial ?: RecurringRule(
                        name = "", amountPaise = 0, categoryId = 0, dayOfMonth = 1,
                        startMonth = YearMonth.now().toString(),
                    )
                    onSave(
                        base.copy(
                            name = name.trim(),
                            amountPaise = parsedAmount ?: return@TextButton,
                            dayOfMonth = parsedDay ?: return@TextButton,
                            categoryId = categoryId ?: return@TextButton,
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { if (confirmDelete) onDelete() else confirmDelete = true }) {
                        Text(if (confirmDelete) "Tap again to delete" else "Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
