package com.knowyourbills.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.knowyourbills.app.domain.Nature
import com.knowyourbills.app.domain.PersonFlow

/** Whether entries in a category are money going out (a spend) or coming in (extra money). */
enum class CategoryKind { EXPENSE, INCOME }

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /**
     * The category's symbol: a glyph key such as "food" (see ui/Glyphs.kt). Older rows hold an
     * emoji instead; Glyphs.forCategory maps those, so the column keeps its old name.
     */
    val emoji: String,
    /** Index into the UI's category colour palette. */
    val colorIndex: Int,
    /** Null = no monthly limit. */
    val monthlyLimitPaise: Long? = null,
    val sortOrder: Int = 0,
    /** Deleted categories are archived so past history keeps its labels. */
    val archived: Boolean = false,
    /** Added in database version 2. Existing categories become EXPENSE. */
    @ColumnInfo(defaultValue = "EXPENSE")
    val kind: CategoryKind = CategoryKind.EXPENSE,
    /**
     * Added in database version 3. Set (e.g. LENT) when entries here are money between you and a
     * person: logging one asks "who?" and updates their balance on the People tab. Null = normal.
     */
    val personFlow: PersonFlow? = null,
    /**
     * Added in database version 8. What kind of spending this is (need, keep in check, treat…),
     * which is how the Performance coach weighs it. Null = not chosen yet: guessed from the name.
     */
    val nature: Nature? = null,
) {
    val isIncome: Boolean get() = kind == CategoryKind.INCOME
    /** The chosen nature, or a guess from the name until one is chosen in Settings. */
    val effectiveNature: Nature get() = nature ?: Nature.guess(name, personFlow != null)
}

@Entity(
    tableName = "transactions",
    indices = [
        Index("yearMonth"),
        Index("timestamp"),
        // One auto-cut per rule per month. Manual entries have recurringId = NULL, which SQLite
        // never treats as a duplicate.
        Index(value = ["recurringId", "yearMonth"], unique = true),
        Index("personId"),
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
    /** Added in database version 3. Who this entry was with, for categories that have a [Category.personFlow]. */
    val personId: Long? = null,
)

/** Someone you lend to or borrow from. Their balance is worked out from their entries, never stored. */
@Entity(tableName = "people", indices = [Index(value = ["name"], unique = true)])
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** NOCASE: "rahul" and "Rahul" are the same person. */
    @ColumnInfo(collate = ColumnInfo.NOCASE)
    val name: String,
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
