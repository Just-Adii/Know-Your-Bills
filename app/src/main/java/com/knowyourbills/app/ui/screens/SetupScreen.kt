package com.knowyourbills.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.CategoryKind
import com.knowyourbills.app.data.RecurringRule
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.domain.Nature
import com.knowyourbills.app.domain.PersonFlow
import com.knowyourbills.app.domain.RecurringSchedule
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryPicker
import com.knowyourbills.app.ui.CategoryBadge
import com.knowyourbills.app.ui.Glyph
import com.knowyourbills.app.ui.GlyphBadge
import com.knowyourbills.app.ui.Glyphs
import com.knowyourbills.app.ui.theme.categoryColor
import com.knowyourbills.app.ui.theme.categoryInk
import com.knowyourbills.app.ui.theme.positive
import com.knowyourbills.app.ui.MoneyField
import com.knowyourbills.app.ui.SectionHead
import com.knowyourbills.app.ui.SheetPage
import com.knowyourbills.app.ui.SlidersArt
import com.knowyourbills.app.ui.sheetItem
import androidx.compose.foundation.lazy.LazyListScope
import com.knowyourbills.app.ui.SettingRow
import com.knowyourbills.app.ui.UiState
import java.time.LocalDate
import java.time.YearMonth

private sealed interface Editing {
    data object Income : Editing
    data class CategoryEdit(val category: Category?, val kind: CategoryKind) : Editing
    data class RuleEdit(val rule: RecurringRule?) : Editing
}

@Composable
fun SetupScreen(state: UiState, vm: AppViewModel, onMenu: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Editing?>(null) }

    SheetPage(
        title = "Settings",
        subtitle = "Make the app yours: money, auto-cuts, categories.",
        onMenu = onMenu,
        art = { SlidersArt() },
    ) {
        sheetItem { SectionHead("wallet", "Monthly money") }
        spaced {
            SettingRow(
                leading = { GlyphBadge("wallet", tint = MaterialTheme.colorScheme.positive) },
                title = "Monthly income",
                subtitle = if (state.incomePaise > 0) Money.format(state.incomePaise) + " · carries over each month" else "Not set yet",
                onClick = { editing = Editing.Income },
            )
        }

        sheetItem { SectionHead("repeat", "Auto-cuts", "SIPs, rent, subscriptions: taken out automatically on their day") }
        spacedItems(state.rules, key = { "r${it.id}" }) { rule ->
            val c = state.categoryById[rule.categoryId]
            SettingRow(
                leading = { CategoryBadge(c) },
                title = rule.name,
                subtitle = "${Money.format(rule.amountPaise)} · every month on day ${rule.dayOfMonth}" +
                    if (!rule.active) " · paused" else "",
                onClick = { editing = Editing.RuleEdit(rule) },
                trailing = { Switch(checked = rule.active, onCheckedChange = { vm.setRuleActive(rule, it) }) },
            )
        }
        sheetItem { AddButton("Add auto-cut") { editing = Editing.RuleEdit(null) } }

        sheetItem { SectionHead("shopping", "Spending categories", "Tap one to rename it, change its symbol or set a limit") }
        spacedItems(state.expenseCategories, key = { "c${it.id}" }) { c ->
            SettingRow(
                leading = { CategoryBadge(c) },
                title = c.name,
                subtitle = "${c.effectiveNature.label} · " +
                    (c.monthlyLimitPaise?.let { "Limit ${Money.format(it)} / month" } ?: "No limit") +
                    (c.personFlow?.let { " · asks who" } ?: ""),
                onClick = { editing = Editing.CategoryEdit(c, CategoryKind.EXPENSE) },
            )
        }
        sheetItem { AddButton("Add category") { editing = Editing.CategoryEdit(null, CategoryKind.EXPENSE) } }

        sheetItem { SectionHead("arrowIn", "Money-in sources", "Extra money on top of your monthly income, via \"Got money\"") }
        spacedItems(state.incomeSources, key = { "i${it.id}" }) { c ->
            SettingRow(
                leading = { CategoryBadge(c) },
                title = c.name,
                subtitle = "Adds to what you have this month" + (c.personFlow?.let { " · asks who" } ?: ""),
                onClick = { editing = Editing.CategoryEdit(c, CategoryKind.INCOME) },
            )
        }
        sheetItem { AddButton("Add money-in source") { editing = Editing.CategoryEdit(null, CategoryKind.INCOME) } }
    }

    when (val e = editing) {
        null -> Unit
        Editing.Income -> AmountDialog(
            title = "Monthly income",
            message = "Your regular money each month (salary, pocket money). It carries over automatically.\n\n" +
                "Got extra? A bonus, a gift, someone paying you back: use \"Got money\" on the Add screen. " +
                "That adds to this amount instead of replacing it.",
            initialPaise = state.incomePaise.takeIf { it > 0 },
            onDismiss = { editing = null },
            onSave = { paise ->
                paise?.let { vm.setIncome(it) }
                editing = null
            },
        )
        is Editing.CategoryEdit -> CategoryDialog(
            initial = e.category,
            kind = e.kind,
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

/** One row on the sheet with a little space under it. */
private fun LazyListScope.spaced(content: @Composable () -> Unit) =
    sheetItem { Box(Modifier.padding(bottom = 8.dp)) { content() } }

private fun <T> LazyListScope.spacedItems(list: List<T>, key: (T) -> Any, content: @Composable (T) -> Unit) =
    list.forEach { x -> sheetItem(key = key(x)) { Box(Modifier.padding(bottom = 8.dp)) { content(x) } } }

/** A dashed-feeling "add" row: violet text and a plus glyph on a soft violet card. */
@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = colors.primary.copy(alpha = 0.08f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Glyph("add", tint = colors.primary, size = 18.dp)
            Spacer(Modifier.width(8.dp))
            Text(label, color = colors.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    initial: Category?,
    kind: CategoryKind,
    nextColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
) {
    var glyph by remember { mutableStateOf(initial?.let(Glyphs::forCategory) ?: "other") }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var limit by remember { mutableStateOf(initial?.monthlyLimitPaise?.let(Money::toInput).orEmpty()) }
    var flow by remember { mutableStateOf(initial?.personFlow) }
    // Null = "not chosen", shown as the guess from the name until you pick one.
    var nature by remember { mutableStateOf(initial?.nature) }
    // A spend can be lending or paying back; money in can be getting back or borrowing.
    val flowChoices = PersonFlow.entries.filter { it.moneyIn == (kind == CategoryKind.INCOME) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colorIndex = initial?.colorIndex ?: nextColorIndex

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val what = if (kind == CategoryKind.INCOME) "money-in source" else "category"
            Text(if (initial == null) "New $what" else "Edit $what")
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphBadge(glyph, tint = categoryInk(colorIndex), background = categoryColor(colorIndex).copy(alpha = 0.18f), size = 52.dp)
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(24) },
                        label = { Text("Name") },
                        placeholder = { Text(if (kind == CategoryKind.INCOME) "e.g. Freelance" else "e.g. Rent") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Symbol", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Glyphs.categoryChoices.forEach { g ->
                        val on = g == glyph
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                                .clickable { glyph = g },
                            contentAlignment = Alignment.Center,
                        ) {
                            Glyph(g, tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, size = 21.dp)
                        }
                    }
                }
                // Limits only make sense for spending.
                if (kind == CategoryKind.EXPENSE) {
                    MoneyField(limit, { limit = it }, "Monthly limit (optional)", placeholder = "No limit")
                }
                // How the Performance coach weighs this spending. Lent / Paid back are always "People".
                if (kind == CategoryKind.EXPENSE && flow == null) {
                    val current = nature ?: Nature.guess(name, false)
                    Text("What kind of spending is it?", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${current.label}: ${current.blurb}" + if (nature == null) " (guessed from the name)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Nature.choosable.forEach { n ->
                            FilterChip(
                                selected = current == n,
                                onClick = { nature = n },
                                leadingIcon = { Glyph(n.glyph, size = 16.dp) },
                                label = { Text(n.label) },
                            )
                        }
                    }
                }
                Text("Ask who it was with?", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Asks for a name each time you log it, and keeps a running total on the People tab.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = flow == null, onClick = { flow = null }, label = { Text("No") })
                    flowChoices.forEach { f ->
                        FilterChip(selected = flow == f, onClick = { flow = f }, label = { Text("Yes: ${f.label}") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val base = initial ?: Category(name = "", emoji = "", colorIndex = nextColorIndex, kind = kind)
                    onSave(
                        base.copy(
                            name = name.trim(),
                            emoji = glyph,
                            monthlyLimitPaise = if (kind == CategoryKind.EXPENSE) Money.parse(limit) else null,
                            personFlow = flow,
                            nature = if (kind == CategoryKind.EXPENSE && flow == null) nature else null,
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
    val defaultCategory = state.expenseCategories.firstOrNull { it.name.contains("SIP", ignoreCase = true) }
        ?: state.expenseCategories.firstOrNull()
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
                CategoryPicker(state.expenseCategories, categoryId) { categoryId = it }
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
