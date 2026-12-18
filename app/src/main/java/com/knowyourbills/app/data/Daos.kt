package com.knowyourbills.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<Category>>

    @Query("SELECT * FROM categories")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    /** Every category, archived too (settling up may need to bring "Got back" back). */
    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    suspend fun all(): List<Category>

    /** Includes archived ones, so deleting all money-in sources doesn't bring the defaults back. */
    @Query("SELECT COUNT(*) FROM categories WHERE kind = 'INCOME'")
    suspend fun incomeCount(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM categories")
    suspend fun maxSortOrder(): Int

    @Insert
    suspend fun insert(category: Category): Long

    @Insert
    suspend fun insertAll(categories: List<Category>)

    @Update
    suspend fun update(category: Category)
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions WHERE yearMonth = :yearMonth ORDER BY timestamp DESC, id DESC")
    fun observeMonth(yearMonth: String): Flow<List<Txn>>

    /** Every entry ever, for the Performance report and Profile stats. */
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<Txn>>

    /** Every entry linked to a person, from all months: balances are all-time, not monthly. */
    @Query("SELECT * FROM transactions WHERE personId IS NOT NULL ORDER BY timestamp DESC, id DESC")
    fun observeWithPerson(): Flow<List<Txn>>

    /** Used when two people are merged (renaming "rahul" to an existing "Rahul"). */
    @Query("UPDATE transactions SET personId = :toId WHERE personId = :fromId")
    suspend fun movePerson(fromId: Long, toId: Long)

    @Insert
    suspend fun insert(txn: Txn): Long

    /** Returns -1 when this rule already has an entry for the month. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringDuplicate(txn: Txn): Long

    @Update
    suspend fun update(txn: Txn)

    @Delete
    suspend fun delete(txn: Txn)
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY dayOfMonth, id")
    fun observeAll(): Flow<List<RecurringRule>>

    @Query("SELECT * FROM recurring WHERE active = 1")
    suspend fun active(): List<RecurringRule>

    @Insert
    suspend fun insert(rule: RecurringRule): Long

    @Update
    suspend fun update(rule: RecurringRule)

    @Delete
    suspend fun delete(rule: RecurringRule)
}

@Dao
interface IncomeDao {
    @Query("SELECT * FROM month_income WHERE yearMonth = :yearMonth")
    fun observe(yearMonth: String): Flow<MonthIncome?>

    @Query("SELECT * FROM month_income")
    fun observeAll(): Flow<List<MonthIncome>>

    @Query("SELECT * FROM month_income WHERE yearMonth = :yearMonth")
    suspend fun get(yearMonth: String): MonthIncome?

    @Query("SELECT * FROM month_income WHERE yearMonth < :yearMonth ORDER BY yearMonth DESC LIMIT 1")
    suspend fun latestBefore(yearMonth: String): MonthIncome?

    @Upsert
    suspend fun upsert(income: MonthIncome)
}

@Dao
interface PersonDao {
    @Query("SELECT * FROM people ORDER BY name")
    fun observeAll(): Flow<List<Person>>

    /** Case-insensitive, because the name column is NOCASE. */
    @Query("SELECT * FROM people WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): Person?

    @Insert
    suspend fun insert(person: Person): Long

    @Update
    suspend fun update(person: Person)

    @Delete
    suspend fun delete(person: Person)
}
