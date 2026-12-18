package com.knowyourbills.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** "December 2026". */
fun YearMonth.label(): String = "${month.getDisplayName(TextStyle.FULL, Locale.getDefault())} $year"

/** "Dec 2026". */
fun YearMonth.shortLabel(): String = "${month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} $year"

/**
 * The tappable "December 2026" heading (with a down caret) that opens [MonthPickerSheet].
 * [text] overrides the label (e.g. "All time").
 */
@Composable
fun MonthHeading(month: YearMonth, onClick: () -> Unit, text: String = month.label(), modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent, modifier = modifier) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Glyph("caretDown", tint = MaterialTheme.colorScheme.primary, size = 18.dp)
            }
        }
    }
}

/**
 * Pick any month you've used the app in, from any year: each year is a 4 × 3 grid of months,
 * newest year first. Months before you started (or in the future) are greyed out; months with
 * entries get a small dot. With [onAllTime], an "All time" option sits at the top.
 *
 * [selected] is null when "All time" is the current choice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthPickerSheet(
    first: YearMonth,
    last: YearMonth,
    selected: YearMonth?,
    monthsWithEntries: Set<YearMonth>,
    onPick: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
    onAllTime: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val start = minOf(first, last)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceContainerLowest) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Pick a month", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            if (onAllTime != null) {
                item {
                    val on = selected == null
                    Surface(
                        onClick = onAllTime,
                        shape = MaterialTheme.shapes.medium,
                        color = if (on) colors.primary else colors.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Glyph("infinity", tint = if (on) colors.onPrimary else colors.primary, size = 20.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "All time · ${start.shortLabel()} – ${last.shortLabel()}",
                                color = if (on) colors.onPrimary else colors.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            // Newest year first: the month you most likely want is near the top.
            for (year in last.year downTo start.year) {
                item(key = year) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            year.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        Month.entries.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { m ->
                                    val ym = YearMonth.of(year, m)
                                    MonthCell(
                                        ym = ym,
                                        enabled = ym in start..last,
                                        isSelected = ym == selected,
                                        hasEntries = ym in monthsWithEntries,
                                        onClick = { onPick(ym) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    ym: YearMonth,
    enabled: Boolean,
    isSelected: Boolean,
    hasEntries: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        color = when {
            isSelected -> colors.primary
            enabled -> colors.surfaceContainer
            else -> Color.Transparent
        },
        modifier = modifier.height(52.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                textAlign = TextAlign.Center,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> colors.onPrimary
                    enabled -> colors.onSurface
                    else -> colors.onSurface.copy(alpha = 0.25f)
                },
            )
            // A dot under months that have something logged.
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !hasEntries -> Color.Transparent
                            isSelected -> colors.onPrimary
                            else -> colors.primary
                        },
                    ),
            )
        }
    }
}
