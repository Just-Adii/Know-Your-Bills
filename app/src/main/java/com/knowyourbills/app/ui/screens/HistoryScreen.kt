package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import com.knowyourbills.app.ui.MonthControls
import com.knowyourbills.app.ui.ReceiptArt
import com.knowyourbills.app.ui.SheetButton
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.sheetItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryPicker
import com.knowyourbills.app.ui.AppCard
import com.knowyourbills.app.ui.CategoryBadge
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.theme.positive
import com.knowyourbills.app.ui.EmptyState
import com.knowyourbills.app.ui.HistoryData
import com.knowyourbills.app.ui.MonthHeading
import com.knowyourbills.app.ui.MonthPickerSheet
import com.knowyourbills.app.ui.label
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.YearMonth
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
private val periodFormat = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
fun HistoryScreen(
    state: UiState,
    history: HistoryData,
    vm: AppViewModel,
    snackbar: SnackbarHostState,
    onMenu: () -> Unit = {},
    onAdd: () -> Unit = {},
) {
    var selected by remember { mutableStateOf<Txn?>(null) }
    // Which month is on screen. Saved as "2026-12" text so it survives rotation.
    var monthText by rememberSaveable { mutableStateOf(state.month.toString()) }
    val month = YearMonth.parse(monthText)
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }

    // The current month is already loaded; any other month is read from the database on demand.
    val txns = if (month == state.month) {
        state.txns
    } else {
        val flow = remember(month) { vm.monthTxns(month) }
        flow.collectAsStateWithLifecycle(emptyList()).value
    }
    val groups = remember(txns) {
        txns.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
    }
    val spent = txns.filter { !it.skipped && state.categoryById[it.categoryId]?.isIncome != true }.sumOf { it.amountPaise }

    val cameIn = txns.filter { !it.skipped && state.categoryById[it.categoryId]?.isIncome == true }.sumOf { it.amountPaise }
    val first = history.firstMonth ?: state.month

    SheetPage(
        title = "History",
        subtitle = "Every entry, day by day. Tap one to edit.",
        onMenu = onMenu,
        art = { ReceiptArt() },
        header = {
            MonthControls(
                text = month.label(),
                canBack = month > first,
                canForward = month < state.month,
                onBack = { monthText = month.minusMonths(1).toString() },
                onForward = { monthText = month.plusMonths(1).toString() },
                onPick = { picking = true },
            )
        },
        bottomAction = { SheetButton("Add an entry", "add", onAdd) },
    ) {
        sheetItem { MonthGlance(month, txns.size, spent, cameIn, groups.mapKeys { it.key.dayOfMonth }.mapValues { (_, l) -> l.filter { t -> !t.skipped && state.categoryById[t.categoryId]?.isIncome != true }.sumOf { it.amountPaise } }) }
        if (txns.isEmpty()) {
            sheetItem {
                EmptyState(
                    "leaf",
                    if (month == state.month) "Nothing logged this month yet" else "Nothing logged in ${month.label()}",
                    if (month == state.month) "Head to Add. It takes two taps." else "Months with a dot in the picker have entries.",
                )
            }
        }
        groups.forEach { (date, list) ->
            val spentThatDay = list.filter { !it.skipped && state.categoryById[it.categoryId]?.isIncome != true }
                .sumOf { it.amountPaise }
            sheetItem(key = "d$date") { DayHeader(date, spentThatDay) }
            // Each day's entries share one soft card, like a page of a statement.
            sheetItem(key = "c$date") {
                AppCard(padding = 4.dp, spacing = 0.dp) {
                    list.forEachIndexed { i, t ->
                        TxnRow(t, state, zone) { selected = t }
                        if (i != list.lastIndex) {
                            HorizontalDivider(Modifier.padding(start = 64.dp, end = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    if (picking) {
        MonthPickerSheet(
            first = history.firstMonth ?: state.month,
            last = state.month,
            selected = month,
            monthsWithEntries = history.monthsWithEntries,
            onPick = {
                monthText = it.toString()
                picking = false
            },
            onDismiss = { picking = false },
        )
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
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph("calendar", tint = MaterialTheme.colorScheme.primary, size = 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(
            "${Money.format(totalPaise)} spent",
            style = MaterialTheme.typography.labelMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The month at a glance: three soft chips (entries, spent, came in) and a row of thin day bars,
 * one per day of the month, so you can see which days were heavy without reading a number.
 */
@Composable
private fun MonthGlance(month: YearMonth, entries: Int, spent: Long, cameIn: Long, byDay: Map<Int, Long>) {
    val colors = MaterialTheme.colorScheme
    AppCard(spacing = 14.dp) {
        Column {
            Text("${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} at a glance", style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
            Text(
                "Period ${month.atDay(1).format(periodFormat)} – ${month.atEndOfMonth().format(periodFormat)}",
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = colors.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlanceChip("Entries", entries.toString(), colors.primary, Modifier.weight(1f))
            GlanceChip("Spent", Money.format(spent), colors.tertiary, Modifier.weight(1f))
            GlanceChip("Came in", Money.format(cameIn), colors.positive, Modifier.weight(1f))
        }
        val max = byDay.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
        val primary = colors.primary
        val pink = colors.tertiary
        val track = colors.surfaceContainerHigh
        Canvas(Modifier.fillMaxWidth().height(46.dp)) {
            val days = month.lengthOfMonth()
            val slot = size.width / days
            val w = (slot * 0.55f).coerceAtMost(8.dp.toPx())
            for (d in 1..days) {
                val v = (byDay[d] ?: 0L).toFloat() / max
                val x = slot * (d - 1) + (slot - w) / 2
                drawRoundRect(track, Offset(x, size.height - 4.dp.toPx()), Size(w, 4.dp.toPx()), CornerRadius(w / 2))
                if (v > 0f) {
                    val h = (size.height * v).coerceAtLeast(6.dp.toPx())
                    drawRoundRect(
                        Brush.verticalGradient(listOf(pink, primary), startY = size.height - h, endY = size.height),
                        Offset(x, size.height - h),
                        Size(w, h),
                        CornerRadius(w / 2),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlanceChip(label: String, value: String, dot: Color, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.medium)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TxnRow(txn: Txn, state: UiState, zone: ZoneId, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val category = state.categoryById[txn.categoryId]
    val time = Instant.ofEpochMilli(txn.timestamp).atZone(zone).format(timeFormat)
    val person = txn.personId?.let { state.personById[it] }
    val subtitle = buildString {
        if (txn.recurringId != null) append(if (txn.skipped) "skipped · " else "auto-cut · ")
        person?.let { append("${it.name} · ") }
        append(txn.note ?: time)
    }
    // A small marker glyph before the subtitle: auto-cut, skipped, or a person.
    val marker = when {
        txn.recurringId != null && txn.skipped -> "skip"
        txn.recurringId != null -> "repeat"
        person != null -> "profile"
        else -> null
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .alpha(if (txn.skipped) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category?.name ?: "Unknown", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (marker != null) {
                    Glyph(marker, tint = colors.onSurfaceVariant, size = 12.dp)
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val moneyIn = category?.isIncome == true
        Text(
            (if (moneyIn) "+" else "−") + Money.format(txn.amountPaise),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (moneyIn) colors.positive else colors.onSurface,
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
        title = { Text(if (isAutoCut) "Auto-cut" else "Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isAutoCut) {
                    Text(
                        if (txn.skipped) "Skipped this month, so it isn't counted."
                        else "Didn't pay this one this month? Skip it and the money comes back to your balance.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = { onSkip(!txn.skipped) }, modifier = Modifier.fillMaxWidth()) {
                        Glyph(if (txn.skipped) "repeat" else "skip", size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (txn.skipped) "Count it again" else "Skip this month")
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
                Text("Spent", style = MaterialTheme.typography.labelLarge)
                CategoryPicker(spendChoices, categoryId) { categoryId = it }
                Text("Got money", style = MaterialTheme.typography.labelLarge)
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
