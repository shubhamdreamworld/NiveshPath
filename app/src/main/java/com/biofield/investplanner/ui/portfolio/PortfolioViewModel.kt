package com.biofield.investplanner.ui.portfolio

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.AllocationCalculator
import com.biofield.investplanner.calc.AssetClass
import com.biofield.investplanner.calc.CasCsvParser
import com.biofield.investplanner.calc.DriftRow
import com.biofield.investplanner.calc.tax.TaxEngine
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.bundled.MfCategory
import com.biofield.investplanner.data.db.HoldingDao
import com.biofield.investplanner.data.db.HoldingEntity
import com.biofield.investplanner.data.db.ImportBatchEntity
import com.biofield.investplanner.data.db.NavEntryEntity
import com.biofield.investplanner.data.db.NetWorthSnapshotEntity
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.db.TransactionEntity
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.data.repo.HoldingValuation
import com.biofield.investplanner.data.repo.PortfolioRepository
import com.biofield.investplanner.data.repo.PortfolioSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/** Debt-MF units bought on/after this date are taxed at slab regardless of holding (Finance Act 2023, s.50AA). */
private val DEBT_MF_SLAB_RULE_FROM: LocalDate = LocalDate.of(2023, 4, 1)

/** Target allocation (percent by class) used for drift education; derived from the user's risk band and the templates file. */
fun targetAllocationFor(band: Int): Map<AssetClass, Double> = when (band) {
    1 -> mapOf(AssetClass.EQUITY to 25.0, AssetClass.DEBT to 45.0, AssetClass.RETIREMENT to 20.0, AssetClass.CASH to 5.0, AssetClass.GOLD to 5.0)
    2 -> mapOf(AssetClass.EQUITY to 35.0, AssetClass.DEBT to 35.0, AssetClass.RETIREMENT to 20.0, AssetClass.CASH to 5.0, AssetClass.GOLD to 5.0)
    3 -> mapOf(AssetClass.EQUITY to 45.0, AssetClass.DEBT to 25.0, AssetClass.RETIREMENT to 20.0, AssetClass.CASH to 5.0, AssetClass.GOLD to 5.0)
    4 -> mapOf(AssetClass.EQUITY to 55.0, AssetClass.DEBT to 20.0, AssetClass.RETIREMENT to 15.0, AssetClass.CASH to 5.0, AssetClass.GOLD to 5.0)
    else -> mapOf(AssetClass.EQUITY to 65.0, AssetClass.DEBT to 15.0, AssetClass.RETIREMENT to 10.0, AssetClass.CASH to 5.0, AssetClass.GOLD to 5.0)
}

data class PortfolioState(
    val summary: PortfolioSummary? = null,
    val snapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val drift: List<DriftRow> = emptyList(),
    val riskBand: Int = 3,
)

@HiltViewModel
class PortfolioViewModel @Inject constructor(
    repo: PortfolioRepository,
    holdingDao: HoldingDao,
    profileDao: ProfileDao,
) : ViewModel() {
    val state: StateFlow<PortfolioState> = combine(repo.observeSummary(), holdingDao.observeSnapshots(), profileDao.observe()) { s, snaps, p ->
        val band = p?.riskBand ?: 3
        PortfolioState(s, snaps, AllocationCalculator.drift(s.allocation, targetAllocationFor(band)), band)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioState())
}

@HiltViewModel
class HoldingEditViewModel @Inject constructor(
    private val holdingDao: HoldingDao,
    private val bundled: BundledData,
    private val prefs: UserPrefs,
) : ViewModel() {
    val categories = MutableStateFlow<List<MfCategory>>(emptyList())
    init { viewModelScope.launch { categories.value = runCatching { bundled.mfCategories().categories }.getOrDefault(emptyList()) } }
    suspend fun load(id: Long): HoldingEntity? = holdingDao.get(id)

    fun save(h: HoldingEntity, initialUnits: Double?, initialCost: Double?, initialDate: LocalDate?, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val id = holdingDao.upsert(h)
            val hid = if (h.id == 0L) id else h.id
            if (h.id == 0L && h.isUnitised && initialUnits != null && initialUnits > 0 && initialCost != null) {
                holdingDao.insertTransaction(TransactionEntity(holdingId = hid, type = "BUY", epochDay = (initialDate ?: LocalDate.now()).toEpochDay(), units = initialUnits, pricePerUnit = initialCost, amount = initialUnits * initialCost))
            }
            if (h.id == 0L && !h.isUnitised && (h.manualValue ?: 0.0) > 0) {
                holdingDao.insertTransaction(TransactionEntity(holdingId = hid, type = if (h.isLiability) "WITHDRAWAL" else "CONTRIBUTION", epochDay = (initialDate ?: LocalDate.now()).toEpochDay(), units = 0.0, pricePerUnit = 0.0, amount = h.manualValue ?: 0.0, note = "Opening balance"))
            }
            if (h.isUnitised && h.latestPrice != null) holdingDao.insertNav(NavEntryEntity(holdingId = hid, price = h.latestPrice, asOfEpochDay = h.priceAsOfEpochDay ?: LocalDate.now().toEpochDay()))
            prefs.markTriggerSeen("FIRST_HOLDING_ADDED")
            onSaved(hid)
        }
    }
    fun delete(h: HoldingEntity) { viewModelScope.launch { holdingDao.deleteTransactions(h.id); holdingDao.deleteNavs(h.id); holdingDao.delete(h) } }
}

data class LotView(val tx: TransactionEntity, val remainingUnits: Double, val holdingDays: Long, val isLongTerm: Boolean, val gainIfSold: Double, val taxIfSold: Double)

data class HoldingDetailState(
    val valuation: HoldingValuation? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val navs: List<NavEntryEntity> = emptyList(),
    val lots: List<LotView> = emptyList(),
    val taxIfSoldTotal: Double = 0.0,
    val taxNotes: List<String> = emptyList(),
)

@HiltViewModel
class HoldingDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val holdingDao: HoldingDao,
    private val repo: PortfolioRepository,
    private val bundled: BundledData,
    private val prefs: UserPrefs,
) : ViewModel() {
    private val holdingId: Long = savedStateHandle.get<Long>("holdingId") ?: 0L
    private val engine = MutableStateFlow<TaxEngine?>(null)
    init { viewModelScope.launch { engine.value = runCatching { TaxEngine(bundled.rulePack(TaxEngine.fiscalYearOf(LocalDate.now()))) }.getOrNull() } }

    val state: StateFlow<HoldingDetailState> = combine(holdingDao.observe(holdingId), holdingDao.observeTransactions(holdingId), holdingDao.observeNavs(holdingId), engine) { h, txns, navs, eng ->
        if (h == null) return@combine HoldingDetailState()
        val v = repo.summarise(listOf(h), txns, emptyList()).valuations.first()
        val lots = if (h.isUnitised && eng != null) lotViews(h, txns, eng) else emptyList()
        HoldingDetailState(v, txns.sortedByDescending { it.epochDay }, navs, lots, lots.sumOf { it.taxIfSold }, lotNotes(h))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HoldingDetailState())

    private fun assetCode(h: HoldingEntity): String = when {
        h.kind == "MF" && h.assetClass == "DEBT" -> "DEBT_MF_POST_20230401"
        h.kind == "GOLD" -> "GOLD"
        h.kind == "REAL_ESTATE" -> "LAND_BUILDING"
        h.kind == "MF" && h.assetClass != "EQUITY" -> "GOLD" // hybrid/other non-equity: 24-month rule as conservative default
        else -> "LISTED_EQUITY"
    }

    private fun lotNotes(h: HoldingEntity): List<String> = buildList {
        if (h.kind == "MF" && h.assetClass == "DEBT") add("Debt MF bought on/after 1 Apr 2023 is taxed at slab regardless of holding; older units follow the 24-month rule.")
        if (h.kind == "MF" && h.assetClass !in setOf("EQUITY", "DEBT")) add("Hybrid/other categories: tax treatment depends on the scheme's equity share (not in bundled data); 24-month rule shown as a conservative default.")
        add("Per-lot FIFO with actual-day holding periods; the ₹1.25 lakh 112A exemption is applied once across all equity lots shown here.")
    }

    private fun lotViews(h: HoldingEntity, txns: List<TransactionEntity>, eng: TaxEngine): List<LotView> {
        val price = h.latestPrice ?: return emptyList()
        // Consume sells FIFO to find remaining units per buy lot
        val buys = txns.filter { it.type == "BUY" }.sortedBy { it.epochDay }.map { it to it.units }.toMutableList()
        var toSell = txns.filter { it.type == "SELL" }.sumOf { it.units }
        for (i in buys.indices) {
            if (toSell <= 0) break
            val take = minOf(buys[i].second, toSell)
            buys[i] = buys[i].first to (buys[i].second - take)
            toSell -= take
        }
        val remaining = buys.filter { it.second > 1e-9 }
        val today = LocalDate.now()
        var exemptionUsed = 0.0
        return remaining.map { (tx, units) ->
            val acquired = LocalDate.ofEpochDay(tx.epochDay)
            // Debt MF: the slab-rate rule applies only to units bought on/after 1 Apr 2023; older lots keep the 24-month 12.5% rule.
            val code = if (h.kind == "MF" && h.assetClass == "DEBT" && acquired.isBefore(DEBT_MF_SLAB_RULE_FROM)) "GOLD" else assetCode(h)
            val lot = TaxEngine.Lot(tx.id, units, tx.pricePerUnit, acquired)
            val r = eng.capitalGains(code, listOf(lot), units, price, today, slabRatePct = 30.0, exemptionAlreadyUsed = exemptionUsed)
            exemptionUsed += r.ltcgExemptionUsed
            val lg = r.lots.first()
            LotView(tx, units, lg.holdingDays, lg.isLongTerm, lg.gain, r.totalTax)
        }
    }

    fun addNav(price: Double, date: LocalDate) {
        viewModelScope.launch {
            val h = holdingDao.get(holdingId) ?: return@launch
            holdingDao.insertNav(NavEntryEntity(holdingId = holdingId, price = price, asOfEpochDay = date.toEpochDay()))
            val latest = h.priceAsOfEpochDay
            if (latest == null || date.toEpochDay() >= latest) holdingDao.upsert(h.copy(latestPrice = price, priceAsOfEpochDay = date.toEpochDay()))
            // Teachable moment: >10% drawdown vs cost
            val v = repo.summarise(listOf(h.copy(latestPrice = price)), holdingDao.transactions(holdingId), emptyList()).valuations.first()
            if (v.invested > 0 && v.value < v.invested * 0.9) prefs.markTriggerSeen("DRAWDOWN_10")
        }
    }
    fun updateValue(value: Double, date: LocalDate) {
        viewModelScope.launch {
            val h = holdingDao.get(holdingId) ?: return@launch
            holdingDao.upsert(h.copy(manualValue = value, valueAsOfEpochDay = date.toEpochDay()))
        }
    }
    fun addTransaction(type: String, units: Double, price: Double, amount: Double, date: LocalDate) {
        viewModelScope.launch {
            holdingDao.insertTransaction(TransactionEntity(holdingId = holdingId, type = type, epochDay = date.toEpochDay(), units = units, pricePerUnit = price, amount = amount))
            if (type == "BUY") prefs.markTriggerSeen("FIRST_SIP_LOGGED")
        }
    }
    fun deleteTransaction(t: TransactionEntity) { viewModelScope.launch { holdingDao.deleteTransaction(t) } }
}

data class ImportState(val parsed: CasCsvParser.Result? = null, val fileName: String = "", val imported: Int = 0, val duplicates: Int = 0, val done: Boolean = false, val error: String? = null)

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val holdingDao: HoldingDao,
    private val prefs: UserPrefs,
) : ViewModel() {
    val state = MutableStateFlow(ImportState())

    fun parse(uri: Uri) {
        viewModelScope.launch {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "statement.csv"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { r -> r.readText() } ?: ""
                    if (text.length > 5_000_000) error("File too large")
                    CasCsvParser.parse(text)
                }
            }
            state.value = result.fold({ ImportState(parsed = it, fileName = name) }, { ImportState(error = it.message ?: "Could not read file", fileName = name) })
        }
    }

    fun reportError(message: String) { state.value = state.value.copy(error = message) }

    fun commit() {
        val parsed = state.value.parsed ?: return
        viewModelScope.launch {
            var imported = 0; var dupes = 0
            val batchId = holdingDao.insertBatch(ImportBatchEntity(importedAt = System.currentTimeMillis(), layout = parsed.layout, statementEpochDay = parsed.statementDate?.toEpochDay(), rowCount = parsed.transactions.size, duplicatesSkipped = 0, skippedRows = parsed.skippedRows, fileName = state.value.fileName))
            val grouped = parsed.transactions.groupBy { (it.isin ?: "") + "|" + it.schemeName }
            for ((_, txns) in grouped) {
                val first = txns.first()
                val existing = holdingDao.findByIsinOrName(first.isin, first.schemeName)
                val hid = existing?.id ?: holdingDao.upsert(
                    HoldingEntity(name = first.schemeName, kind = "MF", assetClass = guessClass(first.schemeName), isUnitised = true, folio = first.folio, isin = first.isin, notes = "Imported from CSV"),
                )
                // Latest NAV from statement
                val latest = txns.maxByOrNull { it.date }
                val h = holdingDao.get(hid)
                if (latest != null && h != null && (h.priceAsOfEpochDay == null || latest.date.toEpochDay() >= h.priceAsOfEpochDay)) {
                    holdingDao.upsert(h.copy(latestPrice = latest.nav, priceAsOfEpochDay = latest.date.toEpochDay()))
                    holdingDao.insertNav(NavEntryEntity(holdingId = hid, price = latest.nav, asOfEpochDay = latest.date.toEpochDay()))
                }
                for (t in txns) {
                    if (t.type == CasCsvParser.TxnType.OTHER) continue
                    if (holdingDao.countDuplicate(hid, t.date.toEpochDay(), t.units, t.amount) > 0) { dupes++; continue }
                    holdingDao.insertTransaction(TransactionEntity(holdingId = hid, type = if (t.type == CasCsvParser.TxnType.BUY) "BUY" else "SELL", epochDay = t.date.toEpochDay(), units = t.units, pricePerUnit = t.nav, amount = t.amount, source = "IMPORT", importBatchId = batchId, note = t.rawType))
                    imported++
                }
            }
            prefs.markTriggerSeen("FIRST_IMPORT")
            state.value = state.value.copy(imported = imported, duplicates = dupes, done = true)
        }
    }

    private fun guessClass(name: String): String {
        val n = name.lowercase()
        return when {
            listOf("liquid", "overnight", "debt", "bond", "gilt", "duration", "money market", "credit", "banking", "psu", "floater").any { it in n } -> "DEBT"
            listOf("gold", "silver").any { it in n } -> "GOLD"
            else -> "EQUITY"
        }
    }
}
