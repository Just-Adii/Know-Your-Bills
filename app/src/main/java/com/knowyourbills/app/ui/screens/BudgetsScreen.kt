package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.AutoCutStatus
import com.knowyourbills.app.ui.CategoryStat
import com.knowyourbills.app.ui.DebtCard
import com.knowyourbills.app.ui.EmojiBadge
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.SectionTitle
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.theme.KnowTheme
import com.knowyourbills.app.ui.theme.budgetColor
import java.time.format.DateTimeFormatter

private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

@Composable
fun BudgetsScreen(state: UiState, vm: AppViewModel, onOpenPeople: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Category?>(null) }
    // Categories with a limit first; the rest keep their own order.
    val ordered = remember(state.activeCategories) {
        state.expenseCategories.sortedBy { it.monthlyLimitPaise == null }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Overview(state) }
        // Borrowed money sits outside the allowance math above, in its own card.
        if (state.debts.isNotEmpty()) item { DebtCard(state.debts, onClick = onOpenPeople) }

        if (state.autoCuts.isNotEmpty()) {
            item { SectionTitle("Auto-cuts this month", "Skip or change one from History") }
            items(state.autoCuts, key = { "r${it.rule.id}" }) { AutoCutRow(it, state) }
        }

        item { SectionTitle("Category limits", "Tap a card to set or change its monthly limit") }
        items(ordered, key = { "c${it.id}" }) { c ->
            BudgetCard(state.stats[c.id] ?: CategoryStat(c, 0)) { editing = c }
        }
    }

    editing?.let { c ->
        AmountDialog(
            title = "${c.emoji} ${c.name}: monthly limit",
            initialPaise = c.monthlyLimitPaise,
            clearLabel = "No limit",
            onDismiss = { editing = null },
            onSave = {
                vm.saveCategory(c.copy(monthlyLimitPaise = it))
                editing = null
            },
        )
    }
}

@Composable
private fun Overview(state: UiState) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OverviewLine("Monthly income", state.incomePaise)
            if (state.extraIncomePaise > 0) OverviewLine("Extra money in", state.extraIncomePaise)
            OverviewLine("Spent so far", -state.spentPaise)
            if (state.committedPaise > 0) OverviewLine("Auto-cuts still to come", -state.committedPaise)
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            val free = state.freeToSpendPaise
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Free to spend", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    Money.format(free),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (free < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun OverviewLine(label: String, paise: Long) {
    Row {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(Money.format(paise))
    }
}

@Composable
private fun BudgetCard(stat: CategoryStat, onClick: () -> Unit) {
    val c = stat.category
    val limit = stat.limitPaise
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(c.emoji, c.colorIndex)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row {
                    Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        if (limit != null) "${Money.format(stat.spentPaise)} / ${Money.format(limit)}"
                        else Money.format(stat.spentPaise),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (limit != null) {
                    val color = budgetColor(stat.usedFraction)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { stat.usedFraction.coerceIn(0f, 1f) },
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.height(6.dp))
                    val left = stat.leftPaise ?: 0
                    Text(
                        if (left >= 0) "${Money.format(left)} left" else "${Money.format(-left)} over the limit",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else color,
                    )
                } else {
                    Text(
                        "No limit · tap to set one",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoCutRow(status: AutoCutStatus, state: UiState) {
    val category = state.categoryById[status.rule.categoryId]
    val txn = status.txn
    val (label, color) = when {
        txn == null -> "Due ${status.dueDate.format(dayMonth)}" to MaterialTheme.colorScheme.secondary
        txn.skipped -> "Skipped this month" to MaterialTheme.colorScheme.onSurfaceVariant
        else -> "Cut on ${status.dueDate.format(dayMonth)}" to MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(category?.emoji ?: "🔁", category?.colorIndex ?: 0)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(status.rule.name, style = MaterialTheme.typography.bodyLarge)
                Text(label, style = MaterialTheme.typography.bodySmall, color = color)
            }
            Text(
                Money.format(txn?.amountPaise ?: status.rule.amountPaise),
                textDecoration = if (txn?.skipped == true) TextDecoration.LineThrough else null,
                color = if (txn?.skipped == true) Color.Gray else Color.Unspecified,
            )
        }
    }
}

// Preview: open this file and click "Split" to see it.
@Preview(name = "Budget cards", showBackground = true, widthDp = 400)
@Composable
private fun BudgetCardsPreview() {
    val s = PreviewData.state
    KnowTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Overview(s)
            DebtCard(s.debts) {}
            // Food (70% used), Social (over limit), Travel (no limit)
            s.expenseCategories.take(3).forEach { c -> BudgetCard(s.stats.getValue(c.id)) {} }
        }
    }
}
