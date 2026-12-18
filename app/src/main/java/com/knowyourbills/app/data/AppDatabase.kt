package com.knowyourbills.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Category::class, Txn::class, RecurringRule::class, MonthIncome::class, Person::class],
    version = 8,
    exportSchema = true,
    autoMigrations = [
        // v2 adds categories.kind. Room compares schemas/1.json with v2 and writes the upgrade
        // (ALTER TABLE ... ADD COLUMN kind ... DEFAULT 'EXPENSE'), so existing data is kept.
        AutoMigration(from = 1, to = 2),
        // v3 adds the people table, transactions.personId and categories.personFlow.
        // Room writes the table/column changes; PeopleMigration then tags the default categories.
        AutoMigration(from = 2, to = 3, spec = AppDatabase.PeopleMigration::class),
        // v8 adds categories.nature (nullable: existing categories keep guessing from their name).
        AutoMigration(from = 7, to = 8),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun txnDao(): TxnDao
    abstract fun recurringDao(): RecurringDao
    abstract fun incomeDao(): IncomeDao
    abstract fun personDao(): PersonDao

    /**
     * Runs once, right after Room's automatic v2 → v3 changes, for people who already had the app.
     * New installs skip this: they get [DefaultCategories], which already have their flows set.
     */
    class PeopleMigration : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL("UPDATE categories SET personFlow = 'LENT' WHERE kind = 'EXPENSE' AND name = 'Lent'")
            db.execSQL("UPDATE categories SET personFlow = 'REPAID' WHERE kind = 'EXPENSE' AND name = 'Debt repay'")
            db.execSQL("UPDATE categories SET personFlow = 'GOT_BACK' WHERE kind = 'INCOME' AND name = 'Got back'")
            // Add a "Borrowed" money-in source. Only when money-in sources already exist: otherwise
            // Repository.runMaintenance seeds the full default set (Borrowed included) on next launch.
            db.execSQL(
                "INSERT INTO categories (name, emoji, colorIndex, monthlyLimitPaise, sortOrder, archived, kind, personFlow) " +
                    "SELECT 'Borrowed', '📥', 7, NULL, (SELECT MAX(sortOrder) FROM categories) + 1, 0, 'INCOME', 'BORROWED' " +
                    "WHERE EXISTS (SELECT 1 FROM categories WHERE kind = 'INCOME')",
            )
        }
    }

    companion object {
        /**
         * v4 changes no tables, only data, so it's a plain hand-written Migration:
         * clearer names for the people categories, and a Snacks category right after Food.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // "Debt repay" sat under Spent but read like "they paid me": rename so "debt" means money they gave you.
                db.execSQL("UPDATE categories SET name = 'Paid back' WHERE kind = 'EXPENSE' AND name = 'Debt repay' AND personFlow = 'REPAID'")
                db.execSQL("UPDATE categories SET name = 'Debt' WHERE kind = 'INCOME' AND name = 'Borrowed' AND personFlow = 'BORROWED'")
                if (db.hasCategory("Snacks")) return
                val food = "SELECT sortOrder FROM categories WHERE name = 'Food' AND kind = 'EXPENSE' AND archived = 0 LIMIT 1"
                // Make room right after Food, then put Snacks there. (No Food? Then at the end of the list.)
                db.execSQL("UPDATE categories SET sortOrder = sortOrder + 1 WHERE sortOrder > ($food)")
                db.execSQL(
                    "INSERT INTO categories (name, emoji, colorIndex, monthlyLimitPaise, sortOrder, archived, kind, personFlow) " +
                        "SELECT 'Snacks', '🍿', 10, NULL, " +
                        "COALESCE(($food) + 1, (SELECT MAX(sortOrder) FROM categories WHERE kind = 'EXPENSE') + 1), 0, 'EXPENSE', NULL " +
                        // Empty database (never opened)? Leave it: the defaults, Snacks included, get seeded instead.
                        "WHERE EXISTS (SELECT 1 FROM categories)",
                )
            }
        }

        /** v5, data only: a Stationery spend category at the end of the list (the empty grid slot). */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (db.hasCategory("Stationery")) return
                db.execSQL(
                    "INSERT INTO categories (name, emoji, colorIndex, monthlyLimitPaise, sortOrder, archived, kind, personFlow) " +
                        "SELECT 'Stationery', '✏️', 11, NULL, " +
                        // After the last spend category, but still before the money-in sources (sortOrder 100+).
                        "(SELECT MAX(sortOrder) FROM categories WHERE kind = 'EXPENSE') + 1, 0, 'EXPENSE', NULL " +
                        // Empty database? The defaults, Stationery included, get seeded instead.
                        "WHERE EXISTS (SELECT 1 FROM categories WHERE kind = 'EXPENSE')",
                )
            }
        }

        /** v6, data only: "Other" back to the end of the spend categories, so Stationery sits before it. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE categories SET sortOrder = " +
                        "(SELECT MAX(sortOrder) FROM categories WHERE kind = 'EXPENSE') + 1 " +
                        "WHERE kind = 'EXPENSE' AND name = 'Other'",
                )
            }
        }

        /** v7, data only: "Bills" becomes "Subscriptions" (Netflix, Spotify, phone plan…). */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (db.hasCategory("Subscriptions")) return
                db.execSQL(
                    "UPDATE categories SET name = 'Subscriptions', emoji = '📺' " +
                        "WHERE kind = 'EXPENSE' AND name = 'Bills' AND emoji = '🧾'",
                )
            }
        }

        private fun SupportSQLiteDatabase.hasCategory(name: String): Boolean =
            query("SELECT 1 FROM categories WHERE name = ?", arrayOf(name)).use { it.moveToFirst() }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "knowyourbills.db")
                .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}
