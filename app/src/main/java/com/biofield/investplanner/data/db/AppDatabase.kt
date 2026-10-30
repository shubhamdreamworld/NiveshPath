package com.biofield.investplanner.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [
        ProfileEntity::class, CashFlowEntity::class, LoanEntity::class, GoalEntity::class, ContributionEntity::class,
        HoldingEntity::class, TransactionEntity::class, NavEntryEntity::class, NetWorthSnapshotEntity::class,
        TaxProfileEntity::class, LessonProgressEntity::class, QuizResultEntity::class, ReminderEntity::class,
        ImportBatchEntity::class, ChecklistStateEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun cashFlowDao(): CashFlowDao
    abstract fun loanDao(): LoanDao
    abstract fun goalDao(): GoalDao
    abstract fun holdingDao(): HoldingDao
    abstract fun taxDao(): TaxDao
    abstract fun learnDao(): LearnDao
    abstract fun reminderDao(): ReminderDao
    abstract fun maintenanceDao(): MaintenanceDao

    /** One-tap local wipe: every user table, in one transaction. */
    suspend fun wipeAllUserData() = withTransaction {
        val m = maintenanceDao()
        m.clearContributions(); m.clearGoals(); m.clearTransactions(); m.clearNavs(); m.clearHoldings()
        m.clearSnapshots(); m.clearLoans(); m.clearCashFlow(); m.clearProfile(); m.clearTax()
        m.clearProgress(); m.clearQuiz(); m.clearReminders(); m.clearBatches(); m.clearChecklist()
    }
}
