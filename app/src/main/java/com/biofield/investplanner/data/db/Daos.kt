package com.biofield.investplanner.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1") fun observe(): Flow<ProfileEntity?>
    @Query("SELECT * FROM profile WHERE id = 1") suspend fun get(): ProfileEntity?
    @Upsert suspend fun upsert(p: ProfileEntity)
}

@Dao
interface CashFlowDao {
    @Query("SELECT * FROM cashflow WHERE id = 1") fun observe(): Flow<CashFlowEntity?>
    @Query("SELECT * FROM cashflow WHERE id = 1") suspend fun get(): CashFlowEntity?
    @Upsert suspend fun upsert(c: CashFlowEntity)
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY id") fun observeAll(): Flow<List<LoanEntity>>
    @Query("SELECT * FROM loans ORDER BY id") suspend fun all(): List<LoanEntity>
    @Query("SELECT * FROM loans WHERE id = :id") suspend fun get(id: Long): LoanEntity?
    @Upsert suspend fun upsert(l: LoanEntity): Long
    @Delete suspend fun delete(l: LoanEntity)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY CASE status WHEN 'ACTIVE' THEN 0 WHEN 'PAUSED' THEN 1 ELSE 2 END, priority, targetEpochDay") fun observeAll(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goals") suspend fun all(): List<GoalEntity>
    @Query("SELECT * FROM goals WHERE id = :id") fun observe(id: Long): Flow<GoalEntity?>
    @Query("SELECT * FROM goals WHERE id = :id") suspend fun get(id: Long): GoalEntity?
    @Query("SELECT COUNT(*) FROM goals WHERE status = 'ACTIVE'") suspend fun activeCount(): Int
    @Upsert suspend fun upsert(g: GoalEntity): Long
    @Delete suspend fun delete(g: GoalEntity)
    @Query("SELECT * FROM contributions WHERE goalId = :goalId ORDER BY epochDay DESC") fun observeContributions(goalId: Long): Flow<List<ContributionEntity>>
    @Query("SELECT * FROM contributions ORDER BY epochDay") suspend fun allContributions(): List<ContributionEntity>
    @Query("SELECT * FROM contributions ORDER BY epochDay") fun observeAllContributions(): Flow<List<ContributionEntity>>
    @Query("SELECT COALESCE(SUM(amount),0) FROM contributions WHERE goalId = :goalId") fun observeContributed(goalId: Long): Flow<Double>
    @Insert suspend fun insertContribution(c: ContributionEntity): Long
    @Delete suspend fun deleteContribution(c: ContributionEntity)
    @Query("DELETE FROM contributions WHERE goalId = :goalId") suspend fun deleteContributions(goalId: Long)
}

@Dao
interface HoldingDao {
    @Query("SELECT * FROM holdings ORDER BY isLiability, assetClass, name") fun observeAll(): Flow<List<HoldingEntity>>
    @Query("SELECT * FROM holdings") suspend fun all(): List<HoldingEntity>
    @Query("SELECT * FROM holdings WHERE id = :id") fun observe(id: Long): Flow<HoldingEntity?>
    @Query("SELECT * FROM holdings WHERE id = :id") suspend fun get(id: Long): HoldingEntity?
    @Query("SELECT * FROM holdings WHERE (isin IS NOT NULL AND isin = :isin) OR (name = :name) LIMIT 1") suspend fun findByIsinOrName(isin: String?, name: String): HoldingEntity?
    @Upsert suspend fun upsert(h: HoldingEntity): Long
    @Delete suspend fun delete(h: HoldingEntity)
    @Query("SELECT * FROM transactions WHERE holdingId = :holdingId ORDER BY epochDay, id") fun observeTransactions(holdingId: Long): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions WHERE holdingId = :holdingId ORDER BY epochDay, id") suspend fun transactions(holdingId: Long): List<TransactionEntity>
    @Query("SELECT * FROM transactions ORDER BY epochDay DESC, id DESC") fun observeAllTransactions(): Flow<List<TransactionEntity>>
    @Query("SELECT * FROM transactions ORDER BY epochDay, id") suspend fun allTransactions(): List<TransactionEntity>
    @Query("SELECT COUNT(*) FROM transactions WHERE holdingId = :holdingId AND epochDay = :epochDay AND ABS(units - :units) < 0.0001 AND ABS(amount - :amount) < 0.5") suspend fun countDuplicate(holdingId: Long, epochDay: Long, units: Double, amount: Double): Int
    @Insert suspend fun insertTransaction(t: TransactionEntity): Long
    @Delete suspend fun deleteTransaction(t: TransactionEntity)
    @Query("DELETE FROM transactions WHERE holdingId = :holdingId") suspend fun deleteTransactions(holdingId: Long)
    @Query("SELECT * FROM nav_entries WHERE holdingId = :holdingId ORDER BY asOfEpochDay") fun observeNavs(holdingId: Long): Flow<List<NavEntryEntity>>
    @Insert suspend fun insertNav(n: NavEntryEntity): Long
    @Query("DELETE FROM nav_entries WHERE holdingId = :holdingId") suspend fun deleteNavs(holdingId: Long)
    @Query("SELECT * FROM net_worth_snapshots ORDER BY month") fun observeSnapshots(): Flow<List<NetWorthSnapshotEntity>>
    @Query("SELECT * FROM net_worth_snapshots ORDER BY month") suspend fun snapshots(): List<NetWorthSnapshotEntity>
    @Upsert suspend fun upsertSnapshot(s: NetWorthSnapshotEntity)
    @Insert suspend fun insertBatch(b: ImportBatchEntity): Long
    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC") fun observeBatches(): Flow<List<ImportBatchEntity>>
}

@Dao
interface TaxDao {
    @Query("SELECT * FROM tax_profiles WHERE fiscalYear = :fy") fun observe(fy: String): Flow<TaxProfileEntity?>
    @Query("SELECT * FROM tax_profiles WHERE fiscalYear = :fy") suspend fun get(fy: String): TaxProfileEntity?
    @Query("SELECT * FROM tax_profiles") suspend fun all(): List<TaxProfileEntity>
    @Upsert suspend fun upsert(t: TaxProfileEntity)
}

@Dao
interface LearnDao {
    @Query("SELECT * FROM lesson_progress") fun observeProgress(): Flow<List<LessonProgressEntity>>
    @Query("SELECT * FROM lesson_progress") suspend fun allProgress(): List<LessonProgressEntity>
    @Query("SELECT * FROM lesson_progress WHERE lessonId = :id") suspend fun progress(id: String): LessonProgressEntity?
    @Query("SELECT * FROM lesson_progress WHERE lessonId = :id") fun observeProgress(id: String): Flow<LessonProgressEntity?>
    @Upsert suspend fun upsert(p: LessonProgressEntity)
    @Query("SELECT * FROM lesson_progress WHERE status = 'COMPLETED' AND nextReviewAt IS NOT NULL AND nextReviewAt <= :now ORDER BY nextReviewAt") fun observeDueReviews(now: Long): Flow<List<LessonProgressEntity>>
    @Insert suspend fun insertQuiz(q: QuizResultEntity): Long
    @Query("SELECT * FROM quiz_results WHERE lessonId = :lessonId ORDER BY attemptAt DESC") fun observeQuiz(lessonId: String): Flow<List<QuizResultEntity>>
    @Query("SELECT COUNT(*) FROM quiz_results") fun observeQuizCount(): Flow<Int>
    @Query("SELECT * FROM checklist_state") fun observeChecklist(): Flow<List<ChecklistStateEntity>>
    @Upsert suspend fun upsertChecklist(c: ChecklistStateEntity)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY nextFireAtEpochDay") fun observeAll(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders") suspend fun all(): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE enabled = 1 AND nextFireAtEpochDay <= :today") suspend fun due(today: Long): List<ReminderEntity>
    @Query("SELECT COUNT(*) FROM reminders") suspend fun count(): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(r: ReminderEntity): Long
    @Update suspend fun update(r: ReminderEntity)
    @Delete suspend fun delete(r: ReminderEntity)
}

@Dao
interface MaintenanceDao {
    @Query("DELETE FROM profile") suspend fun clearProfile()
    @Query("DELETE FROM cashflow") suspend fun clearCashFlow()
    @Query("DELETE FROM loans") suspend fun clearLoans()
    @Query("DELETE FROM goals") suspend fun clearGoals()
    @Query("DELETE FROM contributions") suspend fun clearContributions()
    @Query("DELETE FROM holdings") suspend fun clearHoldings()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM nav_entries") suspend fun clearNavs()
    @Query("DELETE FROM net_worth_snapshots") suspend fun clearSnapshots()
    @Query("DELETE FROM tax_profiles") suspend fun clearTax()
    @Query("DELETE FROM lesson_progress") suspend fun clearProgress()
    @Query("DELETE FROM quiz_results") suspend fun clearQuiz()
    @Query("DELETE FROM reminders") suspend fun clearReminders()
    @Query("DELETE FROM import_batches") suspend fun clearBatches()
    @Query("DELETE FROM checklist_state") suspend fun clearChecklist()
}
