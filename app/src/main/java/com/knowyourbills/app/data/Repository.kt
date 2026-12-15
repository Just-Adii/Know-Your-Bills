package com.knowyourbills.app.data

import androidx.room.withTransaction
import com.knowyourbills.app.domain.PersonFlow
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
    private val people = db.personDao()
    private val maintenanceLock = Mutex()

    val activeCategories: Flow<List<Category>> = categories.observeActive()
    val allCategories: Flow<List<Category>> = categories.observeAll()
    val allRules: Flow<List<RecurringRule>> = rules.observeAll()
    val allPeople: Flow<List<Person>> = people.observeAll()
    val personTxns: Flow<List<Txn>> = txns.observeWithPerson()
    val allTxns: Flow<List<Txn>> = txns.observeAll()
    val allIncomes: Flow<List<MonthIncome>> = incomes.observeAll()

    fun monthTxns(month: YearMonth): Flow<List<Txn>> = txns.observeMonth(month.toString())
    fun income(month: YearMonth): Flow<MonthIncome?> = incomes.observe(month.toString())

    /**
     * Idempotent housekeeping, safe to run on every app open and from the background worker:
     * seed default categories, carry last month's income forward, and apply due auto-cuts.
     */
    suspend fun runMaintenance(today: LocalDate = LocalDate.now()) = maintenanceLock.withLock {
        if (categories.count() == 0) categories.insertAll(DefaultCategories.expense)
        // Also runs once for people upgrading from v1, who have categories but no money-in sources.
        if (categories.incomeCount() == 0) categories.insertAll(DefaultCategories.income)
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

    /** [personName] is for categories with a person flow ("Lent" → to whom?). Blank or null = nobody. */
    suspend fun addTxn(amountPaise: Long, categoryId: Long, note: String?, personName: String? = null): Txn =
        db.withTransaction {
            val txn = Txn(
                amountPaise = amountPaise,
                categoryId = categoryId,
                timestamp = System.currentTimeMillis(),
                yearMonth = YearMonth.now().toString(),
                note = note?.trim()?.ifEmpty { null },
                personId = personIdFor(personName),
            )
            txn.copy(id = txns.insert(txn))
        }

    suspend fun updateTxn(txn: Txn) = txns.update(txn)

    /** Saves an edited entry, linking it to [personName] (created if new; null/blank unlinks it). */
    suspend fun updateTxn(txn: Txn, personName: String?) = db.withTransaction {
        txns.update(txn.copy(personId = personIdFor(personName)))
    }
    suspend fun deleteTxn(txn: Txn) = txns.delete(txn)
    suspend fun restoreTxn(txn: Txn) { txns.insert(txn) }

    // --- people ---

    /** Finds the person by name (ignoring case) or adds them. Null for a blank name. */
    private suspend fun personIdFor(name: String?): Long? {
        val clean = name?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() } ?: return null
        return people.findByName(clean)?.id ?: people.insert(Person(name = clean))
    }

    /**
     * Renames [person]. If the new name already belongs to someone else (you typed "rahul" once
     * and "Rahul" another time), the two are merged: all entries move over to the existing one.
     */
    suspend fun renamePerson(person: Person, newName: String) = db.withTransaction {
        val clean = newName.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return@withTransaction
        val existing = people.findByName(clean)
        if (existing == null || existing.id == person.id) {
            people.update(person.copy(name = clean))
        } else {
            txns.movePerson(person.id, existing.id)
            people.delete(person)
        }
    }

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
    val expense = listOf(
        "🍔" to "Food",
        "🍿" to "Snacks",
        "🎉" to "Social",
        "🚕" to "Travel",
        "🛍️" to "Shopping",
        "📺" to "Subscriptions",
        "📈" to "SIP / Invest",
        "🤝" to "Lent",
        "💳" to "Paid back",
        "💊" to "Health",
        "✏️" to "Stationery",
        "✨" to "Other", // keep last: the catch-all
    ).mapIndexed { i, (emoji, name) ->
        Category(name = name, emoji = emoji, colorIndex = i, sortOrder = i, personFlow = flowFor(name))
    }

    /** Money-in sources: extra money on top of the monthly income. Green-ish palette colours. */
    val income = listOf(
        Triple("💼", "Extra income", 5),
        Triple("🤝", "Got back", 4),
        Triple("📥", "Debt", 7),
        Triple("🎁", "Gift", 9),
        Triple("💰", "Other income", 0),
    ).mapIndexed { i, (emoji, name, color) ->
        Category(
            name = name, emoji = emoji, colorIndex = color, sortOrder = 100 + i,
            kind = CategoryKind.INCOME, personFlow = flowFor(name),
        )
    }

    /** The defaults that ask "who?" when used. Keep in sync with AppDatabase's migrations. */
    private fun flowFor(name: String): PersonFlow? = when (name) {
        "Lent" -> PersonFlow.LENT
        "Paid back" -> PersonFlow.REPAID
        "Got back" -> PersonFlow.GOT_BACK
        "Debt" -> PersonFlow.BORROWED
        else -> null
    }
}
