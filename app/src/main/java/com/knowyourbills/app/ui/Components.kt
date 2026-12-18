package com.knowyourbills.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.domain.AmountInput
import com.knowyourbills.app.domain.Money
import com.knowyourbills.app.ui.theme.categoryColor
import com.knowyourbills.app.ui.theme.isLight

private val moneyPattern = Regex("""^\d{0,8}(\.\d{0,2})?$""")

@Composable
fun SectionTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 18.dp, bottom = 4.dp, start = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The app's soft look: a faint violet-tinted shadow under a hairline lavender border, so cards
 * float gently instead of sitting flat. In dark mode, where shadows don't show, just the hairline.
 */
@Composable
fun Modifier.soft(shape: Shape = MaterialTheme.shapes.large, elevation: Dp = 10.dp): Modifier {
    val c = MaterialTheme.colorScheme
    val lifted = if (c.isLight) {
        shadow(elevation, shape, clip = false, ambientColor = c.primary.copy(alpha = 0.10f), spotColor = c.primary.copy(alpha = 0.16f))
    } else this
    return lifted.border(1.dp, c.outlineVariant, shape)
}

/** A small section heading: a violet glyph and a title, like a date line above a group of cards. */
@Composable
fun SectionHead(glyph: String, title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 4.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(glyph, tint = MaterialTheme.colorScheme.primary, size = 28.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The white card every screen is built from: rounded, flat, floating on the grey page. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 18.dp,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = MaterialTheme.colorScheme.surfaceContainerLowest
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = color, modifier = modifier.fillMaxWidth().soft()) { inner() }
    } else {
        Surface(shape = MaterialTheme.shapes.large, color = color, modifier = modifier.fillMaxWidth().soft()) { inner() }
    }
}

/** A tappable card row used across Settings. */
@Composable
fun SettingRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().soft(MaterialTheme.shapes.medium, 6.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) trailing()
        }
    }
}

/** A small rounded label, e.g. "auto-cut" or "over". */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, glyph: String? = null, filled: Boolean = false) {
    Row(
        modifier
            .clip(CircleShape)
            .background(if (filled) color else color.copy(alpha = 0.13f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (filled) Color.White else color
        if (glyph != null) {
            Glyph(glyph, tint = fg, size = 13.dp)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }
}

@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    placeholder: String? = null,
) {
    val focus = remember { FocusRequester() }
    OutlinedTextField(
        value = value,
        onValueChange = { if (moneyPattern.matches(it)) onValueChange(it) },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        prefix = { Text("₹") },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth().focusRequester(focus),
    )
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The app's own number pad, used on the Add screen and in money dialogs. Long-press backspace clears. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Numpad(
    onKey: (Char) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: Dp = 52.dp,
    keyColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
) {
    val keys = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '0', AmountInput.BACKSPACE)
    val haptic = LocalHapticFeedback.current
    Column(modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val isBackspace = key == AmountInput.BACKSPACE
                    Box(
                        Modifier
                            .weight(1f)
                            .height(keyHeight)
                            .soft(MaterialTheme.shapes.small, 3.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(keyColor)
                            .combinedClickable(
                                onLongClick = if (isBackspace) onClear else null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onKey(key)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isBackspace) {
                            Glyph("backspace", size = 24.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(key.toString(), fontSize = 24.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Edit a money value with the app's own number pad (no phone keyboard).
 * With [clearLabel], the value can be removed (e.g. "No limit").
 */
@Composable
fun AmountDialog(
    title: String,
    initialPaise: Long?,
    onDismiss: () -> Unit,
    onSave: (Long?) -> Unit,
    clearLabel: String? = null,
    message: String? = null,
) {
    var text by remember { mutableStateOf(initialPaise?.let(Money::toInput).orEmpty()) }
    val parsed = Money.parse(text)
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium)
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        "₹",
                        fontSize = 24.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp, end = 4.dp),
                    )
                    Text(
                        text.ifEmpty { "0" },
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                        color = if (text.isEmpty()) colors.onSurfaceVariant.copy(alpha = 0.35f) else colors.onSurface,
                    )
                }
                Numpad(
                    onKey = { text = AmountInput.press(text, it) },
                    onClear = { text = "" },
                    keyHeight = 48.dp,
                    // Keys a shade apart from the dialog itself, so they stand out.
                    keyColor = if (colors.isLight) colors.surfaceContainerLowest else colors.surfaceContainerHighest,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(parsed) }, enabled = parsed != null) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (clearLabel != null && initialPaise != null) {
                    TextButton(onClick = { onSave(null) }) { Text(clearLabel) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
fun TextDialog(title: String, initial: String, label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                label = { Text(label) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(categories: List<Category>, selectedId: Long?, onSelect: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.forEach { c ->
            FilterChip(
                selected = c.id == selectedId,
                onClick = { onSelect(c.id) },
                leadingIcon = { Glyph(Glyphs.forCategory(c), size = 16.dp) },
                label = { Text(c.name) },
            )
        }
    }
}

@Composable
fun EmptyState(glyph: String, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlyphBadge(glyph, tint = MaterialTheme.colorScheme.primary, size = 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** "owes you ₹300" / "you owe ₹600" / "settled", for a [PersonDues.balancePaise]. */
fun duesText(balancePaise: Long): String = when {
    balancePaise > 0 -> "owes you ${Money.format(balancePaise)}"
    balancePaise < 0 -> "you owe ${Money.format(-balancePaise)}"
    else -> "settled"
}

/** Warm apricot: debt gets its own colour so it never reads as your own money. */
@Composable
private fun debtBrush(): Brush {
    val c = MaterialTheme.colorScheme
    return if (c.isLight) {
        Brush.linearGradient(listOf(Color(0xFFFFE3CC), Color(0xFFFFD2B0)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF4A2A14), Color(0xFF3A2010)))
    }
}

/** Initials of the people you owe, overlapping like a little stack of IOUs. */
@Composable
private fun LenderStack(debts: List<Debt>, size: Dp, max: Int = 3) {
    val c = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(-(size / 3))) {
        debts.take(max).forEach { d ->
            Box(
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(c.secondary)
                    .border(2.dp, if (c.isLight) Color(0xFFFFE3CC) else c.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.name.firstOrNull()?.uppercase() ?: "?",
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                    color = c.onSecondary,
                )
            }
        }
        if (debts.size > max) {
            Box(
                Modifier.size(size).clip(CircleShape).background(c.onSecondaryContainer.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("+${debts.size - max}", fontSize = (size.value * 0.36f).sp, color = c.onSecondaryContainer)
            }
        }
    }
}

/**
 * The narrow debt box that sits beside the money card on Add. Only shown when there is debt,
 * and it takes no extra height, so the numpad and tiles never move.
 */
@Composable
fun DebtTile(debts: List<Debt>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = Color.Transparent, modifier = modifier) {
        Column(
            Modifier.background(debtBrush()).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph("debt", tint = c.secondary, size = 16.dp)
                Spacer(Modifier.width(5.dp))
                Text("DEBT", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp, color = c.secondary)
            }
            Column {
                Text(
                    Money.format(debts.sumOf { it.paise }),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("you owe", style = MaterialTheme.typography.labelSmall, color = c.onSecondaryContainer.copy(alpha = 0.7f))
            }
            LenderStack(debts, size = 24.dp)
        }
    }
}

/** The wider debt card on Budgets: who lent you what, kept apart from your money. */
@Composable
fun DebtCard(debts: List<Debt>, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.background(debtBrush()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphBadge("debt", tint = c.secondary, background = c.secondary.copy(alpha = 0.16f), size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("YOU OWE", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp, color = c.secondary)
                    Text(
                        Money.format(debts.sumOf { it.paise }),
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.onSecondaryContainer,
                    )
                }
                LenderStack(debts, size = 32.dp)
            }
            debts.forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(c.secondary))
                    Spacer(Modifier.width(10.dp))
                    Text(d.name, color = c.onSecondaryContainer, modifier = Modifier.weight(1f))
                    Text(Money.format(d.paise), color = c.onSecondaryContainer, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Money you borrowed and haven't paid back yet. It's not counted in your free-to-spend. Tap to see People.",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSecondaryContainer.copy(alpha = 0.65f),
            )
        }
    }
}

/** A round badge with the first letter of a person's name, in a colour picked from the name. */
@Composable
fun PersonAvatar(name: String, size: Dp = 40.dp) {
    val color = categoryColor(Math.floorMod(name.lowercase().hashCode(), com.knowyourbills.app.ui.theme.CategoryPalette.size))
    Box(
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

/**
 * Type a name or tap someone you've dealt with before. Typing filters the chips, so "ra"
 * leaves just Rahul. A new name creates a new person when the entry is saved.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonChooser(name: String, onName: (String) -> Unit, suggestions: List<PersonDues>) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val typed = name.trim()
    val shown = suggestions
        .filter { typed.isEmpty() || it.person.name.contains(typed, ignoreCase = true) }
        .take(8)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { onName(it.take(40)) },
            label = { Text("Name") },
            placeholder = { Text("e.g. Rahul") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        if (shown.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { p ->
                    FilterChip(
                        selected = p.person.name.equals(typed, ignoreCase = true),
                        onClick = { onName(p.person.name) },
                        label = {
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(p.person.name)
                                Text(
                                    duesText(p.balancePaise),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    // Open the keyboard straight away: put the cursor in the box, then ask for the keyboard.
    // (Focus alone doesn't always bring it up inside a dialog.) The chips stay tappable above it.
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
}

