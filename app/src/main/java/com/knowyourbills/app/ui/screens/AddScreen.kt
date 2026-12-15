package com.knowyourbills.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.AmountInput
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.domain.PersonFlow
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryStat
import com.knowyourbills.app.ui.DebtTile
import com.knowyourbills.app.ui.TopBar
import com.knowyourbills.app.ui.Numpad
import com.knowyourbills.app.ui.PersonChooser
import com.knowyourbills.app.ui.PreviewData
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.theme.KnowTheme
import com.knowyourbills.app.ui.theme.budgetColor
import com.knowyourbills.app.ui.theme.categoryColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

/**
 * What the "✓ saved" line under the amount shows, with its Undo. [warning] replaces the tick
 * line when this entry pushed a category past its limit (or close to it).
 */
private data class SavedEntry(val txn: Txn, val category: Category, val personName: String?, val warning: LimitWarning? = null)

/** "⚠️ 🍔 Food: ₹300 over limit" (over = true) or "🍔 Food: 80% used · ₹1,200 left". */
private data class LimitWarning(val text: String, val over: Boolean)

/**
 * Did adding [paise] to [category] cross its limit? Spending is never blocked (this app tracks,
 * it doesn't police), but you hear about it the moment it happens.
 */
private fun limitWarning(category: Category, spentBefore: Long, paise: Long): LimitWarning? {
    val limit = category.monthlyLimitPaise ?: return null
    if (category.isIncome || limit <= 0) return null
    val after = spentBefore + paise
    val name = "${category.emoji} ${category.name}"
    return when {
        after > limit -> LimitWarning("⚠️ $name: ${Money.format(after - limit)} over limit", over = true)
        // Crossing 80% for the first time this month: a heads-up, not an alarm.
        after * 5 >= limit * 4 && spentBefore * 5 < limit * 4 ->
            LimitWarning("$name: ${after * 100 / limit}% used · ${Money.format(limit - after)} left", over = false)
        else -> null
    }
}

/** A tap on a person category ("Lent"), waiting for the "who?" answer before it's saved. */
private data class PendingEntry(val paise: Long, val category: Category, val flow: PersonFlow)

/** The home screen: type an amount, tap a category, done. */
@Composable
fun AddScreen(state: UiState, vm: AppViewModel, onOpenPeople: () -> Unit = {}, onMenu: () -> Unit = {}) {
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var editingNote by remember { mutableStateOf(false) }
    var editingIncome by remember { mutableStateOf(false) }
    var nudge by remember { mutableStateOf(false) }
    // false = logging a spend, true = logging extra money in ("Got money").
    var gotMoney by rememberSaveable { mutableStateOf(false) }
    var lastSaved by remember { mutableStateOf<SavedEntry?>(null) }
    var askWho by remember { mutableStateOf<PendingEntry?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(lastSaved) {
        // A limit warning stays up a little longer than a plain "✓ saved".
        if (lastSaved != null) { delay(if (lastSaved?.warning != null) 6_000 else 4_000); lastSaved = null }
    }
    LaunchedEffect(nudge) {
        if (nudge) { delay(1_500); nudge = false }
    }

    fun save(paise: Long, category: Category, personName: String?) {
        val warning = limitWarning(category, state.stats[category.id]?.spentPaise ?: 0, paise)
        haptic.performHapticFeedback(if (warning?.over == true) HapticFeedbackType.Reject else HapticFeedbackType.LongPress)
        val pendingNote = note
        amount = ""
        note = ""
        gotMoney = false // back to the usual case: most entries are spends
        scope.launch {
            val txn = vm.add(paise, category.id, pendingNote, personName)
            lastSaved = SavedEntry(txn, category, personName, warning)
        }
    }

    AddScreenLayout(
        state = state,
        amount = amount,
        note = note,
        nudge = nudge,
        gotMoney = gotMoney,
        lastSaved = lastSaved,
        onModeChange = { gotMoney = it },
        onIncomeClick = { editingIncome = true },
        onOpenPeople = onOpenPeople,
        onMenu = onMenu,
        onNote = { editingNote = true },
        onUndo = {
            lastSaved?.let { vm.delete(it.txn) }
            lastSaved = null
        },
        onPick = { category ->
            val paise = Money.parse(amount)
            if (paise == null) {
                nudge = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                val flow = category.personFlow
                // Lent / Paid back / Debt / Got back: ask who first. Everything else saves now.
                if (flow != null) askWho = PendingEntry(paise, category, flow) else save(paise, category, null)
            }
        },
        onKey = {
            amount = AmountInput.press(amount, it)
            nudge = false
        },
        onClear = { amount = "" },
    )

    if (editingIncome) {
        AmountDialog(
            title = "Monthly income",
            message = "Your regular money each month (salary, pocket money). It carries over automatically.\n\n" +
                "Got extra? A bonus, a gift, someone paying you back: use \"+ Got money\" on this screen. " +
                "That adds to this amount instead of replacing it.",
            initialPaise = state.incomePaise.takeIf { it > 0 },
            onDismiss = { editingIncome = false },
            onSave = { paise ->
                paise?.let { vm.setIncome(it) }
                editingIncome = false
            },
        )
    }
    askWho?.let { pending ->
        WhoDialog(
            pending = pending,
            state = state,
            onDismiss = { askWho = null },
            onSave = { name ->
                askWho = null
                save(pending.paise, pending.category, name)
            },
        )
    }
    if (editingNote) {
        TextDialog(
            title = "Note",
            initial = note,
            label = "e.g. dinner with Rahul",
            onDismiss = { editingNote = false },
            onSave = {
                note = it
                editingNote = false
            },
        )
    }
}

/**
 * The Add screen's look, with no state of its own: it draws whatever it's given and reports
 * taps through the on… callbacks. That makes it easy to preview with fake data.
 */
@Composable
private fun AddScreenLayout(
    state: UiState,
    amount: String,
    note: String,
    nudge: Boolean,
    gotMoney: Boolean,
    lastSaved: SavedEntry?,
    onModeChange: (Boolean) -> Unit,
    onIncomeClick: () -> Unit,
    onOpenPeople: () -> Unit,
    onMenu: () -> Unit,
    onNote: () -> Unit,
    onUndo: () -> Unit,
    onPick: (Category) -> Unit,
    onKey: (Char) -> Unit,
    onClear: () -> Unit,
) {
    val monthName = state.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    // Same top bar as every other screen (☰ in the same spot), titled with the month.
    // The month used to sit inside the green card; moving it up here keeps the screen's height unchanged.
    TopBarAndContent(monthName, onMenu, committedPaise = state.committedPaise) {
        if (state.debts.isEmpty() || state.totalInPaise == 0L) {
            SummaryCard(state, onClick = onIncomeClick)
        } else {
            // Your money and their money, side by side: same height, so nothing below moves.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard(state, onClick = onIncomeClick, modifier = Modifier.weight(1f).fillMaxHeight())
                DebtTile(state.debts, onClick = onOpenPeople, modifier = Modifier.width(118.dp).fillMaxHeight())
            }
        }
        AmountArea(amount, note, nudge, gotMoney, lastSaved, onModeChange, onNote, onUndo)
        CategoryGrid(
            categories = if (gotMoney) state.incomeCategories else state.quickCategories,
            state = state,
            amountReady = Money.parse(amount) != null,
            modifier = Modifier.weight(1f),
            onPick = onPick,
        )
        // 48dp keys (a little under the 52dp default) pay for the top bar; still a comfortable thumb target.
        Numpad(onKey = onKey, onClear = onClear, keyHeight = 48.dp)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TopBarAndContent(title: String, onMenu: () -> Unit, committedPaise: Long, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title, onMenu) {
            if (committedPaise > 0) {
                Text(
                    "🔁 ${Money.format(committedPaise)} auto-cuts due",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp), content = content)
    }
}

@Composable
private fun SummaryCard(state: UiState, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            if (state.totalInPaise == 0L) {
                Text(
                    "Set this month's money 👋",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer,
                )
                Text(
                    "Tap here. You only do this once; it carries over.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                )
            } else {
                val left = state.leftPaise
                val used = if (state.totalInPaise > 0) state.spentPaise.toFloat() / state.totalInPaise else 1f
                val ofWhat = buildString {
                    append(Money.format(state.incomePaise))
                    if (state.extraIncomePaise > 0) append(" + ${Money.format(state.extraIncomePaise)} extra")
                }
                Text(
                    Money.format(left),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (left < 0) colors.error else colors.onPrimaryContainer,
                )
                Text(
                    if (left < 0) "over your $ofWhat for the month" else "left of $ofWhat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { used.coerceIn(0f, 1f) },
                    color = budgetColor(used),
                    trackColor = colors.onPrimaryContainer.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                )
            }
        }
    }
}

@Composable
private fun AmountArea(
    amount: String,
    note: String,
    nudge: Boolean,
    gotMoney: Boolean,
    lastSaved: SavedEntry?,
    onModeChange: (Boolean) -> Unit,
    onNote: () -> Unit,
    onUndo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ModeSwitch(gotMoney, onModeChange, Modifier.fillMaxWidth(0.8f))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                if (gotMoney) "+₹" else "₹",
                fontSize = 24.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp, end = 4.dp),
            )
            Text(
                amount.ifEmpty { "0" },
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    amount.isEmpty() -> colors.onSurfaceVariant.copy(alpha = 0.35f)
                    gotMoney -> colors.primary // money in shows green
                    else -> colors.onSurface
                },
            )
        }
        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
            when {
                nudge -> Text(
                    "Type an amount first 👇",
                    color = colors.error,
                    style = MaterialTheme.typography.labelLarge,
                )
                lastSaved != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    val (txn, cat, who, warning) = lastSaved
                    val whoText = who?.let { " · $it" }.orEmpty()
                    Text(
                        when {
                            warning != null -> warning.text
                            cat.isIncome -> "✓ +${Money.format(txn.amountPaise)} from ${cat.emoji} ${cat.name}$whoText"
                            else -> "✓ ${Money.format(txn.amountPaise)} → ${cat.emoji} ${cat.name}$whoText"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (warning?.over == true) FontWeight.Bold else null,
                        color = when {
                            warning?.over == true -> colors.error
                            warning != null -> Color(0xFFE0A100) // same amber as an 80%-full budget bar
                            else -> colors.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TextButton(onClick = onUndo) { Text("Undo") }
                }
                else -> TextButton(onClick = onNote) {
                    Text(
                        if (note.isBlank()) "+ note (optional)" else "📝 $note",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** "Lent ₹500 to…": pick or type the person before the entry is saved. */
@Composable
private fun WhoDialog(pending: PendingEntry, state: UiState, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val amount = Money.format(pending.paise)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(whoQuestion(pending.flow, amount)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PersonChooser(name, { name = it }, state.peopleFor(pending.flow))
                if (name.isNotBlank()) {
                    Text(
                        afterThis(name.trim(), pending, state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim()) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun whoQuestion(flow: PersonFlow, amount: String) = when (flow) {
    PersonFlow.LENT -> "Lent $amount to…"
    PersonFlow.GOT_BACK -> "Got $amount back from…"
    PersonFlow.BORROWED -> "Took $amount (debt) from…"
    PersonFlow.REPAID -> "Paid $amount back to…"
}

/** "After this: Ayush owes you ₹1,500", so you can see the effect before saving. */
private fun afterThis(name: String, pending: PendingEntry, state: UiState): String {
    val existing = state.people.firstOrNull { it.person.name.equals(name, ignoreCase = true) }
    val who = existing?.person?.name ?: name
    val after = (existing?.balancePaise ?: 0) + pending.flow.sign * pending.paise
    return "After this: " + when {
        after > 0 -> "$who owes you ${Money.format(after)}"
        after < 0 -> "you owe $who ${Money.format(-after)}"
        else -> "you and $who are settled ✓"
    }
}

/** "− Spent" / "+ Got money" toggle above the amount. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSwitch(gotMoney: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    // Two equal halves; icon = {} hides the default tick so the labels stay on one line.
    SingleChoiceSegmentedButtonRow(modifier) {
        SegmentedButton(
            selected = !gotMoney,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {},
            modifier = Modifier.weight(1f),
        ) { Text("− Spent", maxLines = 1) }
        SegmentedButton(
            selected = gotMoney,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {},
            modifier = Modifier.weight(1f),
        ) { Text("+ Got money", maxLines = 1) }
    }
}

@Composable
private fun CategoryGrid(
    categories: List<Category>,
    state: UiState,
    amountReady: Boolean,
    modifier: Modifier,
    onPick: (Category) -> Unit,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    CategoryTile(c, state.stats[c.id], amountReady, Modifier.weight(1f)) { onPick(c) }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    category: Category,
    stat: CategoryStat?,
    ready: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        categoryColor(category.colorIndex).copy(alpha = if (ready) 0.34f else 0.16f),
        label = "tile",
    )
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = bg, modifier = modifier.height(70.dp)) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(category.emoji, fontSize = 22.sp)
            Text(
                category.name,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val left = stat?.leftPaise
            if (left != null) {
                Text(
                    if (left >= 0) "${Money.format(left)} left" else "${Money.format(-left)} over",
                    fontSize = 10.sp,
                    color = budgetColor(stat.usedFraction),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Previews: open this file and click "Split" (top-right of the editor) to see these live.
// Edit any code above (sizes, colours, text) and the pictures update in a second or two.
// ---------------------------------------------------------------------------------------------

@Preview(name = "Add screen", showBackground = true, widthDp = 400, heightDp = 860)
@Composable
private fun AddScreenPreview() {
    KnowTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AddScreenLayout(
                state = PreviewData.state,
                amount = "250",
                note = "",
                nudge = false,
                gotMoney = false,
                lastSaved = null,
                onModeChange = {},
                onIncomeClick = {}, onOpenPeople = {}, onMenu = {}, onNote = {}, onUndo = {}, onPick = {}, onKey = {}, onClear = {},
            )
        }
    }
}

@Preview(name = "Summary card: first run", showBackground = true, widthDp = 400)
@Composable
private fun SummaryCardFirstRunPreview() {
    KnowTheme { Box(Modifier.padding(16.dp)) { SummaryCard(PreviewData.firstRunState, onClick = {}) } }
}

@Preview(name = "Category tiles", showBackground = true, widthDp = 400)
@Composable
private fun CategoryTilesPreview() {
    val s = PreviewData.state
    KnowTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Food (70% used), Social (over limit), Travel (no limit)
            s.quickCategories.take(3).forEach { c ->
                CategoryTile(c, s.stats[c.id], ready = true, modifier = Modifier.weight(1f)) {}
            }
        }
    }
}
