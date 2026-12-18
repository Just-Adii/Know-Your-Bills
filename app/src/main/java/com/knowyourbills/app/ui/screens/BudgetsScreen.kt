package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppCard
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.AutoCutStatus
import com.knowyourbills.app.ui.CategoryBadge
import com.knowyourbills.app.ui.CategoryStat
import com.knowyourbills.app.ui.DebtCard
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.Glyphs
import com.knowyourbills.app.ui.Pill
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.SectionHead
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.WalletArt
import com.knowyourbills.app.ui.sheetItem
import com.knowyourbills.app.ui.TickMeter
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.theme.CardInk
import com.knowyourbills.app.ui.theme.KnowTheme
import com.knowyourbills.app.ui.theme.categoryCard
import com.knowyourbills.app.ui.theme.positive
import java.time.format.DateTimeFormatter

private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

/** How much of each stacked card hides under the next one. */
private val Overlap = 26.dp

@Composable
fun BudgetsScreen(state: UiState, vm: AppViewModel, onOpenPeople: () -> Unit = {}, onMenu: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Category?>(null) }
    // Categories with a limit first; the rest keep their own order.
    val ordered = remember(state.activeCategories) {
        state.expenseCategories.sortedBy { it.monthlyLimitPaise == null }
    }
    val free = state.freeToSpendPaise

    SheetPage(
        title = "Budgets",
        subtitle = "Your money for the month, card by card.",
        onMenu = onMenu,
        art = { WalletArt() },
        header = {
            // The headline number lives up here, big and white.
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    Money.format(free),
                    style = MaterialTheme.typography.displaySmall,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (free < 0) Color(0xFFFFC2CB) else Color.White,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "free to spend",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        },
    ) {
        sheetItem { Overview(state) }
        // Borrowed money sits outside the allowance math above, in its own card.
        if (state.debts.isNotEmpty()) sheetItem { Box(Modifier.padding(top = 12.dp)) { DebtCard(state.debts, onClick = onOpenPeople) } }

        if (state.autoCuts.isNotEmpty()) {
            sheetItem { SectionHead("repeat", "Auto-cuts this month", "Skip or change one from History") }
            sheetItem {
                AppCard(padding = 6.dp, spacing = 0.dp) {
                    state.autoCuts.forEach { AutoCutRow(it, state) }
                }
            }
        }

        sheetItem { SectionHead("budgets", "Category limits", "Tap a card to set or change its monthly limit") }
        // A wallet of cards: each one tucks under the next, so the whole set reads at a glance.
        sheetItem {
            Column {
                ordered.forEachIndexed { i, c ->
                    BudgetCard(
                        stat = state.stats[c.id] ?: CategoryStat(c, 0),
                        tucked = if (i < ordered.lastIndex) Overlap else 0.dp,
                    ) { editing = c }
                }
            }
        }
    }

    editing?.let { c ->
        AmountDialog(
            title = "${c.name}: monthly limit",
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

/**
 * Free to spend, then one bar split into what's spent, what's still to be auto-cut, and what's
 * free, with the numbers underneath in the same colours.
 */
@Composable
private fun Overview(state: UiState) {
    val colors = MaterialTheme.colorScheme
    val free = state.freeToSpendPaise
    val total = state.totalInPaise.coerceAtLeast(1)
    AppCard {
        Text("This month's money", style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
        Text("of ${Money.format(state.totalInPaise)} in", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
        val parts = listOf(
            Triple("Spent", state.spentPaise, colors.primary),
            Triple("Auto-cuts due", state.committedPaise, colors.tertiary),
            Triple("Free", free.coerceAtLeast(0), colors.primary.copy(alpha = 0.22f)),
        )
        Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
            val shown = parts.filter { it.second > 0 }
            shown.forEachIndexed { i, (_, paise, color) ->
                Box(Modifier.weight(paise.toFloat() / total).fillMaxHeight().background(color))
                if (i != shown.lastIndex) Spacer(Modifier.width(3.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            parts.forEach { (label, paise, color) ->
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(6.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                    Text(Money.format(paise), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Row {
            Text("Monthly income", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(Money.format(state.incomePaise), style = MaterialTheme.typography.bodyMedium)
        }
        if (state.extraIncomePaise > 0) {
            Row {
                Text("Extra money in", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("+${Money.format(state.extraIncomePaise)}", style = MaterialTheme.typography.bodyMedium, color = colors.positive)
            }
        }
    }
}

/**
 * One full-colour category card. [tucked] is how much of its bottom the next card covers: the
 * card is laid out that much shorter, so the next one slides over its (empty) lower edge.
 */
@Composable
private fun BudgetCard(stat: CategoryStat, tucked: Dp, onClick: () -> Unit) {
    val c = stat.category
    val limit = stat.limitPaise
    val over = (stat.leftPaise ?: 0) < 0
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = categoryCard(c.colorIndex),
        contentColor = CardInk,
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val h = (p.height - tucked.roundToPx()).coerceAtLeast(0)
                layout(p.width, h) { p.place(0, 0) }
            },
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp + tucked)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(Glyphs.forCategory(c), tint = CardInk, size = 21.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            limit == null -> "No limit · tap to set one"
                            over -> "${Money.format(-(stat.leftPaise ?: 0))} over ${Money.format(limit)}"
                            else -> "${Money.format(stat.leftPaise ?: 0)} left of ${Money.format(limit)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CardInk.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Money.format(stat.spentPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (over) Pill("over", Color(0xFFC81E3A), filled = true, glyph = "warn")
                }
            }
            if (limit != null) {
                Spacer(Modifier.height(12.dp))
                TickMeter(
                    fraction = stat.usedFraction,
                    from = if (over) Color(0xFFC81E3A) else CardInk.copy(alpha = 0.85f),
                    to = if (over) Color(0xFFC81E3A) else CardInk,
                    track = CardInk.copy(alpha = 0.14f),
                    height = 14.dp,
                )
            }
        }
    }
}

@Composable
private fun AutoCutRow(status: AutoCutStatus, state: UiState) {
    val colors = MaterialTheme.colorScheme
    val category = state.categoryById[status.rule.categoryId]
    val txn = status.txn
    val (label, color) = when {
        txn == null -> "Due ${status.dueDate.format(dayMonth)}" to colors.tertiary
        txn.skipped -> "Skipped this month" to colors.onSurfaceVariant
        else -> "Cut on ${status.dueDate.format(dayMonth)}" to colors.positive
    }
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryBadge(category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(status.rule.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph("repeat", tint = color, size = 13.dp)
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = color)
            }
        }
        Text(
            Money.format(txn?.amountPaise ?: status.rule.amountPaise),
            fontWeight = FontWeight.SemiBold,
            textDecoration = if (txn?.skipped == true) TextDecoration.LineThrough else null,
            color = if (txn?.skipped == true) colors.onSurfaceVariant else colors.onSurface,
        )
    }
}

// Preview: open this file and click "Split" to see it.
@Preview(name = "Budgets", showBackground = true, widthDp = 400, heightDp = 1000)
@Composable
private fun BudgetCardsPreview() {
    val s = PreviewData.state
    KnowTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Overview(s)
                DebtCard(s.debts) {}
                // Food (70% used), Snacks (over limit), Social (no limit)
                val cats = s.expenseCategories.take(4)
                Column {
                    cats.forEachIndexed { i, c ->
                        BudgetCard(s.stats.getValue(c.id), if (i < cats.lastIndex) Overlap else 0.dp) {}
                    }
                }
            }
        }
    }
}
