package com.knowyourbills.app.data

import androidx.room.withTransaction
import com.knowyourbills.app.domain.RecurringSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class Repository(private val db: AppDatabase) {
    private val categories = db.categoryDao()
    private val txns = db.txnDao()
    private val rules = db.recurringDao()
    private val incomes = db.incomeDao()
    private val maintenanceLock = Mutex()

    val activeCategories: Flow<List<Category>> = categories.observeActive()
    val allCategories: Flow<List<Category>> = categories.observeAll()
    val allRules: Flow<List<RecurringRule>> = rules.observeAll()

    fun monthTxns(month: YearMonth): Flow<List<Txn>> = txns.observeMonth(month.toString())
    fun income(month: YearMonth): Flow<MonthIncome?> = incomes.observe(month.toString())
    fun usage(from: Long, to: Long): Flow<List<CategoryUsage>> = txns.observeUsage(from, to)

    /**
     * Idempotent housekeeping, safe to run on every app open and from the background worker:
     * seed default categories, carry last month's income forward, and apply due auto-cuts.
     */
    suspend fun runMaintenance(today: LocalDate = LocalDate.now()) = maintenanceLock.withLock {
        if (categories.count() == 0) categories.insertAll(DefaultCategories.all)
        val month = YearMonth.from(today).toString()
        if (incomes.get(month) == null) {
            incomes.latestBefore(month)?.let { incomes.upsert(MonthIncome(month, it.incomePaise)) }
        }
        applyDueAutoCuts(today)
    }

    private suspend fun applyDueAutoCuts(today: LocalDate): Int = db.withTransaction {
        val month = YearMonth.from(today)
        var created = 0
        for (rule in rules.active()) {
            if (!RecurringSchedule.appliesTo(rule.startMonth, month)) continue
            if (!RecurringSchedule.isDue(rule.dayOfMonth, today)) continue
            val due = RecurringSchedule.dueDate(rule.dayOfMonth, month)
            val id = txns.insertIgnoringDuplicate(
                Txn(
                    amountPaise = rule.amountPaise,
                    categoryId = rule.categoryId,
                    timestamp = due.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    yearMonth = month.toString(),
                    note = rule.name,
                    recurringId = rule.id,
                ),
            )
            if (id != -1L) created++
        }
        created
    }

    // --- transactions ---

    suspend fun addTxn(amountPaise: Long, categoryId: Long, note: String?): Txn {
        val txn = Txn(
            amountPaise = amountPaise,
            categoryId = categoryId,
            timestamp = System.currentTimeMillis(),
            yearMonth = YearMonth.now().toString(),
            note = note?.trim()?.ifEmpty { null },
        )
        return txn.copy(id = txns.insert(txn))
    }

    suspend fun updateTxn(txn: Txn) = txns.update(txn)
    suspend fun deleteTxn(txn: Txn) = txns.delete(txn)
    suspend fun restoreTxn(txn: Txn) { txns.insert(txn) }

    // --- income ---

    suspend fun setIncome(month: YearMonth, paise: Long) =
        incomes.upsert(MonthIncome(month.toString(), paise))

    // --- categories ---

    suspend fun saveCategory(category: Category) {
        if (category.id == 0L) {
            categories.insert(category.copy(sortOrder = categories.maxSortOrder() + 1))
        } else {
            categories.update(category)
        }
    }

    // --- auto-cut rules ---

    suspend fun saveRule(rule: RecurringRule) {
        if (rule.id == 0L) rules.insert(rule) else rules.update(rule)
        runMaintenance()
    }

    suspend fun updateRule(rule: RecurringRule) = rules.update(rule)
    suspend fun deleteRule(rule: RecurringRule) = rules.delete(rule)
}

object DefaultCategories {
    val all = listOf(
        "🍔" to "Food",
        "🎉" to "Social",
        "🚕" to "Travel",
        "🛍️" to "Shopping",
        "🧾" to "Bills",
        "📈" to "SIP / Invest",
        "🤝" to "Lent",
        "💳" to "Debt repay",
        "💊" to "Health",
        "✨" to "Other",
    ).mapIndexed { i, (emoji, name) ->
        Category(name = name, emoji = emoji, colorIndex = i, sortOrder = i)
    }
}
