package com.knowyourbills.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.knowyourbills.app.BillsApplication
import com.knowyourbills.app.data.Category
import com.knowyourbills.app.data.MonthIncome
import com.knowyourbills.app.data.Person
import com.knowyourbills.app.data.RecurringRule
import com.knowyourbills.app.data.Txn
import com.knowyourbills.app.domain.DueEntry
import com.knowyourbills.app.domain.Dues
import com.knowyourbills.app.domain.Entry
import com.knowyourbills.app.domain.EntryKind
import com.knowyourbills.app.domain.PersonFlow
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

data class CategoryStat(val category: Category, val spentPaise: Long) {
    val limitPaise: Long? get() = category.monthlyLimitPaise
    val leftPaise: Long? get() = limitPaise?.let { it - spentPaise }
    /** Share of the limit used (may exceed 1). 0 when there is no limit. */
    val usedFraction: Float
        get() = limitPaise?.let { if (it <= 0) 1f else spentPaise.toFloat() / it } ?: 0f
}

/**
 * A person and where you stand with them, across all months.
 * [balancePaise] > 0: they owe you. < 0: you owe them. 0: settled.
 */
data class PersonDues(
    val person: Person,
    val balancePaise: Long,
    /** Their entries, newest first. */
    val entries: List<Txn>,
) {
    val lastActivity: Long get() = entries.firstOrNull()?.timestamp ?: 0
}

/**
 * Everything ever logged, for Performance and Profile. Kept apart from [UiState] so the Add
 * screen never waits on (or recomposes for) the all-months data.
 */
data class HistoryData(
    val loaded: Boolean = false,
    /** Non-skipped entries from all months, as the Insights maths wants them. */
    val entries: List<Entry> = emptyList(),
    /** The same entries as Txns (newest first), for "biggest spend" and similar. */
    val txns: List<Txn> = emptyList(),
    val incomes: Map<YearMonth, Long> = emptyMap(),
) {
    /** The first month with anything logged, or null for a brand-new user. */
    val firstMonth: YearMonth? get() = entries.minOfOrNull { it.month }
    /** Months with at least one entry, for the dots in the month picker. */
    val monthsWithEntries: Set<YearMonth> get() = entries.mapTo(HashSet()) { it.month }
}

/** What you still owe one person, all things netted out. */
data class Debt(val name: String, val paise: Long)

/** An active rule's state for the current month: [txn] is null while the cut is still upcoming. */
data class AutoCutStatus(val rule: RecurringRule, val dueDate: LocalDate, val txn: Txn?)

data class UiState(
    val loaded: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    /** The regular monthly amount (salary, pocket money), set once and carried over. */
    val incomePaise: Long = 0,
    /** Extra money logged this month with "Got money" (bonus, gift, a friend paying you back). Debt not included. */
    val extraIncomePaise: Long = 0,
    /** Money out this month (expense entries only, skipped auto-cuts excluded). */
    val spentPaise: Long = 0,
    /** Upcoming auto-cuts this month that haven't happened yet. */
    val committedPaise: Long = 0,
    /** Active expense categories in their Setup order (for the quick-add grid; fixed so tiles never move). */
    val quickCategories: List<Category> = emptyList(),
    /** Active money-in sources in their Setup order (for the grid in "Got money" mode). */
    val incomeCategories: List<Category> = emptyList(),
    /** All active categories, both kinds, in their own order. */
    val activeCategories: List<Category> = emptyList(),
    val categoryById: Map<Long, Category> = emptyMap(),
    val stats: Map<Long, CategoryStat> = emptyMap(),
    val txns: List<Txn> = emptyList(),
    val rules: List<RecurringRule> = emptyList(),
    val autoCuts: List<AutoCutStatus> = emptyList(),
    /** Everyone you've lent to or borrowed from: biggest balances first, then settled ones by recent activity. */
    val people: List<PersonDues> = emptyList(),
    val personById: Map<Long, Person> = emptyMap(),
) {
    /** Everything you have this month: the monthly income plus any extra money in. */
    val totalInPaise: Long get() = incomePaise + extraIncomePaise
    val leftPaise: Long get() = totalInPaise - spentPaise
    val freeToSpendPaise: Long get() = leftPaise - committedPaise
    /**
     * People you're in debt to overall: lending and borrowing with each person netted out across
     * all months, so someone who gave you ₹500 but owes you ₹2,500 is not here. Biggest first.
     * Debt entries are never part of [leftPaise]; this is shown in its own box instead.
     */
    val debts: List<Debt>
        get() = people.filter { it.balancePaise < 0 }
            .map { Debt(it.person.name, -it.balancePaise) }
            .sortedByDescending { it.paise }
    val expenseCategories: List<Category> get() = activeCategories.filter { !it.isIncome }
    val incomeSources: List<Category> get() = activeCategories.filter { it.isIncome }
    /** Total others owe you. */
    val owedToYouPaise: Long get() = people.sumOf { maxOf(it.balancePaise, 0) }
    /** Total you owe others. */
    val youOwePaise: Long get() = people.sumOf { maxOf(-it.balancePaise, 0) }

    /**
     * People to suggest when logging a [flow] entry. Getting money back? Those who owe you come
     * first. Paying back? Those you owe. Otherwise whoever you dealt with most recently.
     */
    fun peopleFor(flow: PersonFlow?): List<PersonDues> {
        val recent = people.sortedByDescending { it.lastActivity }
        return when (flow) {
            PersonFlow.GOT_BACK -> recent.sortedByDescending { it.balancePaise > 0 }
            PersonFlow.REPAID -> recent.sortedByDescending { it.balancePaise < 0 }
            else -> recent
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as BillsApplication).repository

    /** Changes when the day changes, so month boundaries refresh. */
    private val today = MutableStateFlow(LocalDate.now())

    val state: StateFlow<UiState> = today.flatMapLatest { day ->
        val month = YearMonth.from(day)
        val catalog = combine(repo.activeCategories, repo.allCategories) { active, all -> active to all }

        val dues = combine(repo.allPeople, repo.personTxns) { people, personTxns -> people to personTxns }

        combine(
            catalog,
            repo.monthTxns(month),
            repo.income(month),
            repo.allRules,
            dues,
        ) { (active, all), txns, income, rules, (people, personTxns) ->
            buildState(day, active, all, txns, income, rules, people, personTxns)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    val history: StateFlow<HistoryData> = combine(repo.allTxns, repo.allIncomes, repo.allCategories) { txns, incomes, cats ->
        val byId = cats.associateBy { it.id }
        val counted = txns.filter { !it.skipped }
        HistoryData(
            loaded = true,
            entries = counted.mapNotNull { t ->
                val c = byId[t.categoryId] ?: return@mapNotNull null
                val kind = when {
                    !c.isIncome -> EntryKind.SPENT
                    c.personFlow == PersonFlow.BORROWED -> EntryKind.DEBT
                    else -> EntryKind.MONEY_IN
                }
                Entry(YearMonth.parse(t.yearMonth), t.categoryId, t.amountPaise, kind, t.timestamp)
            },
            txns = counted,
            incomes = incomes.associate { YearMonth.parse(it.yearMonth) to it.incomePaise },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryData())

    /** Every entry of [month], skipped auto-cuts included (History shows those, crossed out). */
    fun monthTxns(month: YearMonth): kotlinx.coroutines.flow.Flow<List<Txn>> = repo.monthTxns(month)

    private val profile = (app as BillsApplication).profile
    val profileName: StateFlow<String> = profile.name
    fun setProfileName(name: String) = profile.setName(name)
    val darkMode: StateFlow<Boolean> = profile.dark
    fun setDarkMode(on: Boolean) = profile.setDark(on)

    /** Called on every app resume (including first launch): rolls the month over and applies any due auto-cuts. */
    fun refresh() {
        val now = LocalDate.now()
        if (today.value != now) today.value = now
        viewModelScope.launch { repo.runMaintenance(now) }
    }

    // Writes run in viewModelScope so they finish even if the calling screen goes away.

    suspend fun add(amountPaise: Long, categoryId: Long, note: String?, personName: String? = null): Txn =
        viewModelScope.async { repo.addTxn(amountPaise, categoryId, note, personName) }.await()

    fun delete(txn: Txn) = viewModelScope.launch { repo.deleteTxn(txn) }
    fun restore(txn: Txn) = viewModelScope.launch { repo.restoreTxn(txn) }

    fun updateTxn(txn: Txn, alsoUpdateRule: Boolean, personName: String?) = viewModelScope.launch {
        repo.updateTxn(txn, personName)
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

    /** Brings [dues] to zero with one "Settled" entry; returns it so the screen can offer Undo. */
    suspend fun settle(dues: PersonDues): Txn? =
        viewModelScope.async { repo.settle(dues.person.id, dues.balancePaise) }.await()

    fun renamePerson(person: Person, name: String) = viewModelScope.launch { repo.renamePerson(person, name) }

    fun saveCategory(category: Category) = viewModelScope.launch { repo.saveCategory(category) }

    fun saveRule(rule: RecurringRule) = viewModelScope.launch { repo.saveRule(rule) }
    fun setRuleActive(rule: RecurringRule, active: Boolean) =
        viewModelScope.launch { repo.saveRule(rule.copy(active = active)) }
    fun deleteRule(rule: RecurringRule) = viewModelScope.launch { repo.deleteRule(rule) }

    private fun buildState(
        day: LocalDate,
        active: List<Category>,
        all: List<Category>,
        txns: List<Txn>,
        income: MonthIncome?,
        rules: List<RecurringRule>,
        people: List<Person>,
        personTxns: List<Txn>,
    ): UiState {
        val month = YearMonth.from(day)
        val incomeIds = all.filter { it.isIncome }.mapTo(HashSet()) { it.id }
        val debtIds = all.filter { it.personFlow == PersonFlow.BORROWED }.mapTo(HashSet()) { it.id }
        val (allIn, moneyOut) = txns.filter { !it.skipped }.partition { it.categoryId in incomeIds }
        // Debt is someone else's money: track it apart from your own money in.
        val moneyIn = allIn.filter { it.categoryId !in debtIds }
        val spentByCategory = moneyOut.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        val cutByRule = txns.filter { it.recurringId != null }.associateBy { it.recurringId }

        val autoCuts = rules
            .filter { it.active && RecurringSchedule.appliesTo(it.startMonth, month) }
            .map { AutoCutStatus(it, RecurringSchedule.dueDate(it.dayOfMonth, month), cutByRule[it.id]) }
            .sortedBy { it.dueDate }

        val categoryById = all.associateBy { it.id }
        val counted = personTxns.filter { !it.skipped }
        val balances = Dues.balances(
            counted.mapNotNull { t ->
                val flow = categoryById[t.categoryId]?.personFlow ?: return@mapNotNull null
                DueEntry(t.personId ?: return@mapNotNull null, flow, t.amountPaise)
            },
        )
        val entriesByPerson = personTxns.groupBy { it.personId }
        val dues = people
            .map { PersonDues(it, balances[it.id] ?: 0, entriesByPerson[it.id].orEmpty()) }
            // People with nothing logged (e.g. their entries were deleted) drop off the list.
            .filter { it.entries.isNotEmpty() }
            .sortedWith(
                compareByDescending<PersonDues> { it.balancePaise != 0L }
                    .thenByDescending { kotlin.math.abs(it.balancePaise) }
                    .thenByDescending { it.lastActivity },
            )

        return UiState(
            loaded = true,
            month = month,
            incomePaise = income?.incomePaise ?: 0,
            extraIncomePaise = moneyIn.sumOf { it.amountPaise },
            spentPaise = moneyOut.sumOf { it.amountPaise },
            committedPaise = autoCuts.filter { it.txn == null }.sumOf { it.rule.amountPaise },
            // `active` already comes sorted by sortOrder from the database.
            quickCategories = active.filter { !it.isIncome },
            incomeCategories = active.filter { it.isIncome },
            activeCategories = active,
            categoryById = categoryById,
            stats = active.filter { !it.isIncome }.associate { it.id to CategoryStat(it, spentByCategory[it.id] ?: 0) },
            txns = txns,
            rules = rules,
            autoCuts = autoCuts,
            people = dues,
            personById = people.associateBy { it.id },
        )
    }
}
