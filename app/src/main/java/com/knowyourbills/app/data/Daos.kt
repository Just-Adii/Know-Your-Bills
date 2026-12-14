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

    @Query(
        "SELECT categoryId, COUNT(*) AS uses FROM transactions " +
            "WHERE timestamp >= :from AND timestamp < :to AND recurringId IS NULL GROUP BY categoryId",
    )
    fun observeUsage(from: Long, to: Long): Flow<List<CategoryUsage>>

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

    @Query("SELECT * FROM month_income WHERE yearMonth = :yearMonth")
    suspend fun get(yearMonth: String): MonthIncome?

    @Query("SELECT * FROM month_income WHERE yearMonth < :yearMonth ORDER BY yearMonth DESC LIMIT 1")
    suspend fun latestBefore(yearMonth: String): MonthIncome?

    @Upsert
    suspend fun upsert(income: MonthIncome)
}
