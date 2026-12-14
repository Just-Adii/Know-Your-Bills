package com.knowyourbills.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    /** Index into the UI's category colour palette. */
    val colorIndex: Int,
    /** Null = no monthly limit. */
    val monthlyLimitPaise: Long? = null,
    val sortOrder: Int = 0,
    /** Deleted categories are archived so past history keeps its labels. */
    val archived: Boolean = false,
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("yearMonth"),
        Index("timestamp"),
        // One auto-cut per rule per month. Manual entries have recurringId = NULL, which SQLite
        // never treats as a duplicate.
        Index(value = ["recurringId", "yearMonth"], unique = true),
    ],
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    val categoryId: Long,
    val timestamp: Long,
    /** "yyyy-MM" of the month this spend counts against. */
    val yearMonth: String,
    val note: String? = null,
    /** Set when created by an auto-cut rule. */
    val recurringId: Long? = null,
    /** An auto-cut you didn't actually pay this month: kept (so it isn't re-created) but not counted. */
    val skipped: Boolean = false,
)

@Entity(tableName = "recurring")
data class RecurringRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountPaise: Long,
    val categoryId: Long,
    /** 1..31; clamped to the month's last day. */
    val dayOfMonth: Int,
    val active: Boolean = true,
    /** "yyyy-MM" of the first month this rule cuts in. */
    val startMonth: String,
)

@Entity(tableName = "month_income")
data class MonthIncome(
    @PrimaryKey val yearMonth: String,
    val incomePaise: Long,
)

data class CategoryUsage(val categoryId: Long, val uses: Int)
