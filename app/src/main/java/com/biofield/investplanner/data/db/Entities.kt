package com.biofield.investplanner.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Single-row household profile (id = 1). Amounts in rupees, dates as epoch days. */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val age: Int = 30,
    val monthlyTakeHome: Double = 0.0,
    val dependants: Int = 0,
    val basicDaMonthly: Double = 0.0,
    val hraMonthly: Double = 0.0,
    val riskBand: Int = 3,
    val riskAnswersJson: String = "[]",
    val horizonYears: Int = 10,
    val incomeStability: Int = 2,
    val hasTermCover: Boolean = false,
    val hasHealthCover: Boolean = false,
    val riskTakenAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cashflow")
data class CashFlowEntity(
    @PrimaryKey val id: Int = 1,
    val takeHome: Double = 0.0,
    val fixedOutgoings: Double = 0.0,
    val variableEstimate: Double = 0.0,
    val essentialExpenses: Double = 0.0,
    val emergencyFundBalance: Double = 0.0,
    val emergencyMonths: Int = 6,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // HOME, CAR, PERSONAL, EDUCATION, CARD, OTHER
    val principal: Double,
    val ratePct: Double,
    val tenureMonths: Int,
    val startEpochDay: Long,
    val emi: Double,
    val isSelfOccupiedHome: Boolean = false,
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // EMERGENCY, EDUCATION, HOME, RETIREMENT, TRAVEL, CUSTOM
    val name: String,
    val targetAmountToday: Double,
    val targetEpochDay: Long,
    val inflationPct: Double = 6.0,
    val existingSavings: Double = 0.0,
    val plannedMonthly: Double = 0.0,
    val stepUpPct: Double = 0.0,
    /** 0..1 share of equity used to blend the expected return. */
    val equityShare: Double = 0.5,
    val priority: Int = 1,
    val status: String = "ACTIVE", // ACTIVE, PAUSED, ACHIEVED
    /** Retirement only: monthly expenses in today's rupees and the SWR used. */
    val monthlyExpensesToday: Double = 0.0,
    val swrPct: Double = 3.25,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "contributions", indices = [Index("goalId")])
data class ContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amount: Double,
    val epochDay: Long,
    val note: String = "",
)

/**
 * A holding: unitised (MF units, stock quantity, gold grams) or balance-based (FD, PPF, EPF, NPS, property, cash).
 * Loans entered as liabilities carry a negative sign in net worth via [isLiability].
 */
@Entity(tableName = "holdings", indices = [Index("goalId")])
data class HoldingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String, // MF, STOCK, ETF, FD_RD, PPF, EPF, NPS, GOLD, REAL_ESTATE, CASH, LIABILITY, OTHER
    val assetClass: String, // EQUITY, DEBT, CASH, GOLD, REAL_ESTATE, RETIREMENT, OTHER
    val categoryId: String? = null, // SEBI category id from mf_categories.json
    val isUnitised: Boolean,
    val latestPrice: Double? = null, // NAV / price per unit / gold price per gram
    val priceAsOfEpochDay: Long? = null,
    val manualValue: Double? = null, // for balance-based holdings
    val valueAsOfEpochDay: Long? = null,
    val terPct: Double? = null,
    val goalId: Long? = null,
    val isLiability: Boolean = false,
    val folio: String? = null,
    val isin: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "transactions", indices = [Index("holdingId"), Index("importBatchId")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val holdingId: Long,
    val type: String, // BUY, SELL, CONTRIBUTION, WITHDRAWAL
    val epochDay: Long,
    val units: Double, // 0 for balance-based flows
    val pricePerUnit: Double, // 0 for balance-based flows
    val amount: Double,
    val source: String = "MANUAL", // MANUAL, IMPORT
    val importBatchId: Long? = null,
    val note: String = "",
)

@Entity(tableName = "nav_entries", indices = [Index("holdingId")])
data class NavEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val holdingId: Long,
    val price: Double,
    val asOfEpochDay: Long,
)

@Entity(tableName = "net_worth_snapshots")
data class NetWorthSnapshotEntity(
    @PrimaryKey val month: String, // yyyy-MM
    val assets: Double,
    val liabilities: Double,
    val equity: Double,
    val debt: Double,
    val cash: Double,
    val gold: Double,
    val realEstate: Double,
    val retirement: Double,
    val other: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tax_profiles")
data class TaxProfileEntity(
    @PrimaryKey val fiscalYear: String,
    val ageBand: String = "BELOW_60",
    val isSalaried: Boolean = true,
    val grossSalary: Double = 0.0,
    val basicDaAnnual: Double = 0.0,
    val hraReceivedAnnual: Double = 0.0,
    val rentPaidAnnual: Double = 0.0,
    val livesInMetro: Boolean = false,
    val otherIncome: Double = 0.0,
    val deduction80C: Double = 0.0,
    val deduction80CCD1B: Double = 0.0,
    val deduction80DSelf: Double = 0.0,
    val selfOrSpouseSenior: Boolean = false,
    val deduction80DParents: Double = 0.0,
    val parentsSenior: Boolean = false,
    val homeLoanInterestSelfOccupied: Double = 0.0,
    val homeLoanInterestLetOut: Double = 0.0,
    val employerNps80CCD2: Double = 0.0,
    val deduction80TTA: Double = 0.0,
    val otherOldRegimeDeductions: Double = 0.0,
    val stcg111A: Double = 0.0,
    val ltcg112A: Double = 0.0,
    val ltcgOther125: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val status: String = "NOT_STARTED", // NOT_STARTED, STARTED, COMPLETED
    val startedAt: Long? = null,
    val completedAt: Long? = null,
    val bestScorePct: Int = 0,
    val nextReviewAt: Long? = null,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val ease: Double = 2.5,
    val pairedActionDoneAt: Long? = null,
)

@Entity(tableName = "quiz_results", indices = [Index("lessonId")])
data class QuizResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lessonId: String,
    val attemptAt: Long,
    val correct: Int,
    val total: Int,
    val isReview: Boolean = false,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // GOAL_REVIEW, SIP_DATE, NOMINEE_KYC, EMERGENCY_TOPUP, UNCLAIMED, CUSTOM
    val title: String,
    val intervalDays: Int,
    val nextFireAtEpochDay: Long,
    val enabled: Boolean,
    val lastFiredAtEpochDay: Long? = null,
    val note: String = "",
)

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val importedAt: Long,
    val layout: String,
    val statementEpochDay: Long?,
    val rowCount: Int,
    val duplicatesSkipped: Int,
    val skippedRows: Int,
    val fileName: String,
)

@Entity(tableName = "checklist_state")
data class ChecklistStateEntity(
    @PrimaryKey val itemId: String,
    val checked: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)
