package com.knowyourbills.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.knowyourbills.app.BillsApplication
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.CategoryUsage
import com.knowyourbills.app.data.MonthIncome
import com.knowyourbills.app.data.RecurringRule
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.RecurringSchedule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CategoryStat(val category: Category, val spentPaise: Long) {
    val limitPaise: Long? get() = category.monthlyLimitPaise
    val leftPaise: Long? get() = limitPaise?.let { it - spentPaise }
    /** Share of the limit used (may exceed 1). 0 when there is no limit. */
    val usedFraction: Float
        get() = limitPaise?.let { if (it <= 0) 1f else spentPaise.toFloat() / it } ?: 0f
}

/** An active rule's state for the current month: [txn] is null while the cut is still upcoming. */
data class AutoCutStatus(val rule: RecurringRule, val dueDate: LocalDate, val txn: Txn?)

data class UiState(
    val loaded: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val incomePaise: Long = 0,
    val spentPaise: Long = 0,
    /** Upcoming auto-cuts this month that haven't happened yet. */
    val committedPaise: Long = 0,
    /** Active categories ordered by recent use (for the quick-add grid). */
    val quickCategories: List<Category> = emptyList(),
    /** Active categories in their own order (for Budgets and Setup). */
    val activeCategories: List<Category> = emptyList(),
    val categoryById: Map<Long, Category> = emptyMap(),
    val stats: Map<Long, CategoryStat> = emptyMap(),
    val txns: List<Txn> = emptyList(),
    val rules: List<RecurringRule> = emptyList(),
    val autoCuts: List<AutoCutStatus> = emptyList(),
) {
    val leftPaise: Long get() = incomePaise - spentPaise
    val freeToSpendPaise: Long get() = leftPaise - committedPaise
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as BillsApplication).repository

    /** Changes when the day changes, so month boundaries and usage ordering refresh. */
    private val today = MutableStateFlow(LocalDate.now())

    val state: StateFlow<UiState> = today.flatMapLatest { day ->
        val month = YearMonth.from(day)
        val zone = ZoneId.systemDefault()
        val startOfToday = day.atStartOfDay(zone).toInstant().toEpochMilli()
        // Usage stops at the start of today, so tiles don't jump around while you're entering things.
        val usageFrom = day.minusDays(45).atStartOfDay(zone).toInstant().toEpochMilli()

        val catalog = combine(
            repo.activeCategories,
            repo.allCategories,
            repo.usage(usageFrom, startOfToday),
        ) { active, all, usage -> Triple(active, all, usage) }

        combine(
            catalog,
            repo.monthTxns(month),
            repo.income(month),
            repo.allRules,
        ) { (active, all, usage), txns, income, rules ->
            buildState(day, active, all, usage, txns, income, rules)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** Called on every app resume (including first launch): rolls the month over and applies any due auto-cuts. */
    fun refresh() {
        val now = LocalDate.now()
        if (today.value != now) today.value = now
        viewModelScope.launch { repo.runMaintenance(now) }
    }

    // Writes run in viewModelScope so they finish even if the calling screen goes away.

    suspend fun add(amountPaise: Long, categoryId: Long, note: String?): Txn =
        viewModelScope.async { repo.addTxn(amountPaise, categoryId, note) }.await()

    fun delete(txn: Txn) = viewModelScope.launch { repo.deleteTxn(txn) }
    fun restore(txn: Txn) = viewModelScope.launch { repo.restoreTxn(txn) }

    fun updateTxn(txn: Txn, alsoUpdateRule: Boolean) = viewModelScope.launch {
        repo.updateTxn(txn)
        if (alsoUpdateRule && txn.recurringId != null) {
            state.value.rules.firstOrNull { it.id == txn.recurringId }?.let {
                repo.updateRule(it.copy(amountPaise = txn.amountPaise, categoryId = txn.categoryId))
            }
        }
    }

    fun setSkipped(txn: Txn, skipped: Boolean) = viewModelScope.launch {
        repo.updateTxn(txn.copy(skipped = skipped))
    }

    fun setIncome(paise: Long) = viewModelScope.launch { repo.setIncome(state.value.month, paise) }

    fun saveCategory(category: Category) = viewModelScope.launch { repo.saveCategory(category) }

    fun saveRule(rule: RecurringRule) = viewModelScope.launch { repo.saveRule(rule) }
    fun setRuleActive(rule: RecurringRule, active: Boolean) =
        viewModelScope.launch { repo.saveRule(rule.copy(active = active)) }
    fun deleteRule(rule: RecurringRule) = viewModelScope.launch { repo.deleteRule(rule) }

    private fun buildState(
        day: LocalDate,
        active: List<Category>,
        all: List<Category>,
        usage: List<CategoryUsage>,
        txns: List<Txn>,
        income: MonthIncome?,
        rules: List<RecurringRule>,
    ): UiState {
        val month = YearMonth.from(day)
        val counted = txns.filter { !it.skipped }
        val spentByCategory = counted.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        val uses = usage.associate { it.categoryId to it.uses }
        val cutByRule = txns.filter { it.recurringId != null }.associateBy { it.recurringId }

        val autoCuts = rules
            .filter { it.active && RecurringSchedule.appliesTo(it.startMonth, month) }
            .map { AutoCutStatus(it, RecurringSchedule.dueDate(it.dayOfMonth, month), cutByRule[it.id]) }
            .sortedBy { it.dueDate }

        return UiState(
            loaded = true,
            month = month,
            incomePaise = income?.incomePaise ?: 0,
            spentPaise = counted.sumOf { it.amountPaise },
            committedPaise = autoCuts.filter { it.txn == null }.sumOf { it.rule.amountPaise },
            quickCategories = active.sortedWith(
                compareByDescending<Category> { uses[it.id] ?: 0 }.thenBy { it.sortOrder }.thenBy { it.id },
            ),
            activeCategories = active,
            categoryById = all.associateBy { it.id },
            stats = active.associate { it.id to CategoryStat(it, spentByCategory[it.id] ?: 0) },
            txns = txns,
            rules = rules,
            autoCuts = autoCuts,
        )
    }
}
