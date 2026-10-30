package com.biofield.investplanner.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.PercentileCalculator
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.bundled.ChecklistsFile
import com.biofield.investplanner.data.bundled.DataStamp
import com.biofield.investplanner.data.bundled.InstrumentsFile
import com.biofield.investplanner.data.bundled.Level
import com.biofield.investplanner.data.bundled.MarketContextFile
import com.biofield.investplanner.data.bundled.MfCategoriesFile
import com.biofield.investplanner.data.bundled.TemplatesFile
import com.biofield.investplanner.data.db.ChecklistStateEntity
import com.biofield.investplanner.data.db.LearnDao
import com.biofield.investplanner.data.db.LessonProgressEntity
import com.biofield.investplanner.data.db.ProfileDao
import com.biofield.investplanner.data.prefs.UserPrefs
import com.biofield.investplanner.ui.learn.Gates
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExploreState(
    val levels: List<Level> = emptyList(),
    val progress: Map<String, LessonProgressEntity> = emptyMap(),
    val skipped: Set<String> = emptySet(),
    val riskBand: Int = 3,
    val horizonYears: Int = 10,
    val language: String = "en",
) {
    fun unlocked(tool: String) = Gates.toolUnlocked(tool, levels, progress, skipped)
    fun toolLevel(tool: String) = Gates.toolLevel(tool, levels)
}

data class BundledSet(
    val market: MarketContextFile? = null, val marketStamp: DataStamp? = null,
    val instruments: InstrumentsFile? = null, val instrumentsStamp: DataStamp? = null,
    val categories: MfCategoriesFile? = null, val categoriesStamp: DataStamp? = null,
    val templates: TemplatesFile? = null, val templatesStamp: DataStamp? = null,
    val checklists: ChecklistsFile? = null, val checklistsStamp: DataStamp? = null,
    /** manifest.json `validUntil`; drives DataExpiryBanner. */
    val validUntil: String? = null,
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val bundled: BundledData,
    learnDao: LearnDao,
    profileDao: ProfileDao,
    private val prefs: UserPrefs,
    private val learnDaoForChecklist: LearnDao,
) : ViewModel() {
    private val levels = MutableStateFlow<List<Level>>(emptyList())
    val data = MutableStateFlow(BundledSet())

    init {
        viewModelScope.launch {
            levels.value = runCatching { bundled.levels() }.getOrDefault(emptyList())
            data.value = BundledSet(
                runCatching { bundled.marketContext() }.getOrNull(), runCatching { bundled.stamp("market_context.json") }.getOrNull(),
                runCatching { bundled.instruments() }.getOrNull(), runCatching { bundled.stamp("instruments.json") }.getOrNull(),
                runCatching { bundled.mfCategories() }.getOrNull(), runCatching { bundled.stamp("mf_categories.json") }.getOrNull(),
                runCatching { bundled.templates() }.getOrNull(), runCatching { bundled.stamp("templates.json") }.getOrNull(),
                runCatching { bundled.checklists() }.getOrNull(), runCatching { bundled.stamp("checklists.json") }.getOrNull(),
                runCatching { bundled.manifest().validUntil }.getOrNull(),
            )
            prefs.markTriggerSeen("FIRST_EXPLORE_VISIT")
        }
    }

    val state: StateFlow<ExploreState> = combine(levels, learnDao.observeProgress(), prefs.settings, profileDao.observe()) { lv, prog, s, p ->
        ExploreState(lv, prog.associateBy { it.lessonId }, s.skippedGates, p?.riskBand ?: 3, p?.horizonYears ?: 10, s.language)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreState())

    val checklist: StateFlow<Map<String, Boolean>> = learnDaoForChecklist.observeChecklist().let { f -> combine(f, levels) { c, _ -> c.associate { it.itemId to it.checked } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun skipToolGate(tool: String) { viewModelScope.launch { prefs.skipGate("TOOL_$tool") } }
    fun setChecklist(id: String, checked: Boolean) { viewModelScope.launch { learnDaoForChecklist.upsertChecklist(ChecklistStateEntity(id, checked)) } }
    fun markScreenerUsed() { viewModelScope.launch { prefs.markTriggerSeen("FIRST_SCREENER_USE") } }
    fun markFoView() { viewModelScope.launch { prefs.markTriggerSeen("FIRST_FO_VIEW") } }

    fun percentile(value: Double, history: List<Double>): Double? = PercentileCalculator.percentile(value, history)
}
