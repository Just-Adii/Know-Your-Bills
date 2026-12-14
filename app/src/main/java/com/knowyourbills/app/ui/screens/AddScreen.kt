package com.knowyourbills.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.AmountInput
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.AmountDialog
import com.knowyourbills.app.ui.AppViewModel
import com.knowyourbills.app.ui.CategoryStat
import com.knowyourbills.app.ui.TextDialog
import com.knowyourbills.app.ui.UiState
import com.knowyourbills.app.ui.theme.budgetColor
import com.knowyourbills.app.ui.theme.categoryColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

/** The home screen: type an amount, tap a category, done. */
@Composable
fun AddScreen(state: UiState, vm: AppViewModel) {
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var editingNote by remember { mutableStateOf(false) }
    var editingIncome by remember { mutableStateOf(false) }
    var nudge by remember { mutableStateOf(false) }
    var lastSaved by remember { mutableStateOf<Pair<Txn, Category>?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(lastSaved) {
        if (lastSaved != null) { delay(4_000); lastSaved = null }
    }
    LaunchedEffect(nudge) {
        if (nudge) { delay(1_500); nudge = false }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        SummaryCard(state, onClick = { editingIncome = true })

        AmountArea(
            amount = amount,
            note = note,
            nudge = nudge,
            lastSaved = lastSaved,
            onNote = { editingNote = true },
            onUndo = {
                lastSaved?.let { vm.delete(it.first) }
                lastSaved = null
            },
        )

        CategoryGrid(
            state = state,
            amountReady = Money.parse(amount) != null,
            modifier = Modifier.weight(1f),
        ) { category ->
            val paise = Money.parse(amount)
            if (paise == null) {
                nudge = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return@CategoryGrid
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val pendingNote = note
            amount = ""
            note = ""
            scope.launch { lastSaved = vm.add(paise, category.id, pendingNote) to category }
        }

        Numpad(
            onKey = {
                amount = AmountInput.press(amount, it)
                nudge = false
            },
            onClear = { amount = "" },
        )
        Spacer(Modifier.height(8.dp))
    }

    if (editingIncome) {
        AmountDialog(
            title = "Income this month",
            message = "What you have to spend this month. It carries over to next month automatically.",
            initialPaise = state.incomePaise.takeIf { it > 0 },
            onDismiss = { editingIncome = false },
            onSave = { paise ->
                paise?.let { vm.setIncome(it) }
                editingIncome = false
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

@Composable
private fun SummaryCard(state: UiState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val monthName = state.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = colors.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    monthName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 1.5.sp,
                    color = colors.onPrimaryContainer.copy(alpha = 0.7f),
                )
                Spacer(Modifier.weight(1f))
                if (state.committedPaise > 0) {
                    Text(
                        "🔁 ${Money.format(state.committedPaise)} auto-cuts due",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            if (state.incomePaise == 0L) {
                Text(
                    "Set this month's money 👋",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "Tap here. You only do this once; it carries over.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                )
            } else {
                val left = state.leftPaise
                val used = state.spentPaise.toFloat() / state.incomePaise
                Text(
                    Money.format(left),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (left < 0) colors.error else colors.onPrimaryContainer,
                )
                Text(
                    if (left < 0) "over your ${Money.format(state.incomePaise)} for the month"
                    else "left of ${Money.format(state.incomePaise)}",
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
    lastSaved: Pair<Txn, Category>?,
    onNote: () -> Unit,
    onUndo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "₹",
                fontSize = 28.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp, end = 4.dp),
            )
            Text(
                amount.ifEmpty { "0" },
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
                color = if (amount.isEmpty()) colors.onSurfaceVariant.copy(alpha = 0.35f) else colors.onSurface,
            )
        }
        Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
            when {
                nudge -> Text(
                    "Type an amount first 👇",
                    color = colors.error,
                    style = MaterialTheme.typography.labelLarge,
                )
                lastSaved != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    val (txn, cat) = lastSaved
                    Text(
                        "✓ ${Money.format(txn.amountPaise)} → ${cat.emoji} ${cat.name}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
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

@Composable
private fun CategoryGrid(
    state: UiState,
    amountReady: Boolean,
    modifier: Modifier,
    onPick: (Category) -> Unit,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.quickCategories.chunked(4).forEach { row ->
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Numpad(onKey: (Char) -> Unit, onClear: () -> Unit) {
    val keys = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '0', AmountInput.BACKSPACE)
    val haptic = LocalHapticFeedback.current
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val isBackspace = key == AmountInput.BACKSPACE
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .combinedClickable(
                                onLongClick = if (isBackspace) onClear else null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onKey(key)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (isBackspace) "⌫" else key.toString(),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
