package com.biofield.investplanner.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biofield.investplanner.calc.Sm2Lite
import com.biofield.investplanner.data.bundled.BundledData
import com.biofield.investplanner.data.bundled.CurriculumManifest
import com.biofield.investplanner.data.bundled.GlossaryEntry
import com.biofield.investplanner.data.bundled.Lesson
import com.biofield.investplanner.data.bundled.Level
import com.biofield.investplanner.data.db.LearnDao
import com.biofield.investplanner.data.db.LessonProgressEntity
import com.biofield.investplanner.data.db.QuizResultEntity
import com.biofield.investplanner.data.prefs.UserPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

const val PASS_PCT = 60

/** Level gates: a level opens when the previous level's lessons are all completed, or the user skipped the gate. */
object Gates {
    fun levelUnlocked(level: Int, levels: List<Level>, progress: Map<String, LessonProgressEntity>, skipped: Set<String>): Boolean {
        if (level <= 0) return true
        if ("LEVEL_$level" in skipped) return true
        val prev = levels.firstOrNull { it.id == level - 1 } ?: return true
        return prev.modules.flatMap { it.lessons }.all { progress[it.id]?.status == "COMPLETED" }
    }

    /** Tool gates map to the level that unlocks them (per curriculum "unlocks"). */
    fun toolUnlocked(tool: String, levels: List<Level>, progress: Map<String, LessonProgressEntity>, skipped: Set<String>): Boolean {
        if ("TOOL_$tool" in skipped) return true
        val level = levels.firstOrNull { tool in it.unlocks } ?: return true
        return level.modules.flatMap { it.lessons }.all { progress[it.id]?.status == "COMPLETED" }
    }

    fun toolLevel(tool: String, levels: List<Level>): Int? = levels.firstOrNull { tool in it.unlocks }?.id
}

data class LearnState(
    val levels: List<Level> = emptyList(),
    val progress: Map<String, LessonProgressEntity> = emptyMap(),
    val skippedGates: Set<String> = emptySet(),
    val suggested: List<Lesson> = emptyList(),
    val dueReviews: Int = 0,
    val diagnosticLevel: Int = -1,
    val language: String = "en",
    val completed: Int = 0,
    val total: Int = 0,
    val streakDays: Int = 0,
)

@HiltViewModel
class LearnViewModel @Inject constructor(
    private val bundled: BundledData,
    private val dao: LearnDao,
    private val prefs: UserPrefs,
) : ViewModel() {
    private val levels = MutableStateFlow<List<Level>>(emptyList())
    init { viewModelScope.launch { levels.value = runCatching { bundled.levels() }.getOrDefault(emptyList()) } }

    val state: StateFlow<LearnState> = combine(levels, dao.observeProgress(), prefs.settings, dao.observeDueReviews(System.currentTimeMillis())) { lv, prog, s, due ->
        val pm = prog.associateBy { it.lessonId }
        val all = lv.flatMap { it.modules.flatMap { m -> m.lessons } }
        val suggested = all.filter { l -> pm[l.id]?.status != "COMPLETED" && l.triggers.any { it in s.seenTriggers } }.take(3)
        val days = prog.mapNotNull { it.completedAt }.map { TimeUnit.MILLISECONDS.toDays(it) }.toSet()
        var streak = 0; var d = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
        while (d in days) { streak++; d-- }
        LearnState(lv, pm, s.skippedGates, suggested, due.size, s.diagnosticLevel, s.language, pm.values.count { it.status == "COMPLETED" }, all.size, streak)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnState())

    fun skipGate(gate: String) { viewModelScope.launch { prefs.skipGate(gate) } }
}

data class LessonState(val lesson: Lesson? = null, val level: Level? = null, val body: String = "", val fallbackEnglish: Boolean = false, val progress: LessonProgressEntity? = null, val language: String = "en", val glossary: List<GlossaryEntry> = emptyList())

@HiltViewModel
class LessonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val bundled: BundledData,
    private val dao: LearnDao,
    prefs: UserPrefs,
) : ViewModel() {
    val lessonId: String = savedStateHandle.get<String>("lessonId") ?: ""
    private val loaded = MutableStateFlow<Triple<Lesson?, Level?, Pair<String, Boolean>>?>(null)
    private val glossary = MutableStateFlow<List<GlossaryEntry>>(emptyList())
    init {
        viewModelScope.launch { prefs.settings.collect { loadLesson(it.language) } }
    }

    private suspend fun loadLesson(language: String) {
        val lesson = bundled.lesson(lessonId)
        val level = bundled.levelOf(lessonId)
        val body = lesson?.let { bundled.lessonBody(it, language) } ?: ("" to false)
        loaded.value = Triple(lesson, level, body)
        glossary.value = runCatching { bundled.glossary().filter { it.lessonId == lessonId } }.getOrDefault(emptyList())
        if (lesson != null) {
            val p = dao.progress(lessonId)
            if (p == null) dao.upsert(LessonProgressEntity(lessonId = lessonId, status = "STARTED", startedAt = System.currentTimeMillis()))
        }
    }

    val state: StateFlow<LessonState> = combine(loaded, dao.observeProgress(lessonId), prefs.settings, glossary) { l, p, s, g ->
        if (l == null) LessonState(language = s.language) else LessonState(l.first, l.second, l.third.first, l.third.second, p, s.language, g)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonState())

    fun markPairedActionDone() { viewModelScope.launch { dao.progress(lessonId)?.let { dao.upsert(it.copy(pairedActionDoneAt = System.currentTimeMillis())) } } }
}

data class QuizState(val lesson: Lesson? = null, val language: String = "en", val index: Int = 0, val chosen: Int? = null, val correct: Int = 0, val finished: Boolean = false, val passed: Boolean = false, val nextReviewDays: Int = 0)

@HiltViewModel
class QuizViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val bundled: BundledData,
    private val dao: LearnDao,
    prefs: UserPrefs,
) : ViewModel() {
    private val lessonId: String = savedStateHandle.get<String>("lessonId") ?: ""
    private val isReview: Boolean = savedStateHandle.get<Boolean>("review") ?: false
    val state = MutableStateFlow(QuizState())

    init {
        viewModelScope.launch {
            val lesson = bundled.lesson(lessonId)
            prefs.settings.collect { state.value = state.value.copy(lesson = lesson, language = it.language) }
        }
    }

    fun choose(i: Int) { if (state.value.chosen == null) state.value = state.value.copy(chosen = i) }

    fun next() {
        val s = state.value; val l = s.lesson ?: return
        val correct = s.correct + if (s.chosen == l.quiz[s.index].answer) 1 else 0
        if (s.index + 1 >= l.quiz.size) finish(correct, l.quiz.size) else state.value = s.copy(index = s.index + 1, chosen = null, correct = correct)
    }

    private fun finish(correct: Int, total: Int) {
        viewModelScope.launch {
            val pct = if (total == 0) 100 else correct * 100 / total
            val passed = pct >= PASS_PCT
            dao.insertQuiz(QuizResultEntity(lessonId = lessonId, attemptAt = System.currentTimeMillis(), correct = correct, total = total, isReview = isReview))
            val p = dao.progress(lessonId) ?: LessonProgressEntity(lessonId = lessonId, startedAt = System.currentTimeMillis())
            val card = Sm2Lite.review(Sm2Lite.Card(p.repetitions, p.intervalDays, p.ease), Sm2Lite.qualityFromScore(correct.toDouble() / maxOf(1, total)))
            val now = System.currentTimeMillis()
            val updated = p.copy(
                status = if (passed || p.status == "COMPLETED") "COMPLETED" else "STARTED",
                completedAt = if (passed) (p.completedAt ?: now) else p.completedAt,
                bestScorePct = maxOf(p.bestScorePct, pct),
                nextReviewAt = if (passed || p.status == "COMPLETED") now + TimeUnit.DAYS.toMillis(card.intervalDays.toLong()) else p.nextReviewAt,
                repetitions = card.repetitions, intervalDays = card.intervalDays, ease = card.ease,
            )
            dao.upsert(updated)
            state.value = state.value.copy(correct = correct, finished = true, passed = passed, nextReviewDays = card.intervalDays)
        }
    }
}

@HiltViewModel
class ReviewViewModel @Inject constructor(private val bundled: BundledData, dao: LearnDao) : ViewModel() {
    private val lessons = MutableStateFlow<Map<String, Lesson>>(emptyMap())
    init { viewModelScope.launch { lessons.value = runCatching { bundled.allLessons().associateBy { it.id } }.getOrDefault(emptyMap()) } }
    val due: StateFlow<List<Pair<LessonProgressEntity, Lesson>>> = combine(dao.observeDueReviews(System.currentTimeMillis()), lessons) { d, l -> d.mapNotNull { p -> l[p.lessonId]?.let { p to it } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val upcoming: StateFlow<List<Pair<LessonProgressEntity, Lesson>>> = combine(dao.observeProgress(), lessons) { all, l ->
        val now = System.currentTimeMillis()
        all.filter { it.status == "COMPLETED" && (it.nextReviewAt ?: 0L) > now }.sortedBy { it.nextReviewAt }.mapNotNull { p -> l[p.lessonId]?.let { p to it } }.take(10)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@HiltViewModel
class GlossaryViewModel @Inject constructor(private val bundled: BundledData, prefs: UserPrefs) : ViewModel() {
    val entries = MutableStateFlow<List<GlossaryEntry>>(emptyList())
    val language = prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    init { viewModelScope.launch { entries.value = runCatching { bundled.glossary() }.getOrDefault(emptyList()) } }
}

@HiltViewModel
class DiagnosticViewModel @Inject constructor(private val bundled: BundledData, private val prefs: UserPrefs) : ViewModel() {
    val manifest = MutableStateFlow<CurriculumManifest?>(null)
    val language = prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    init { viewModelScope.launch { manifest.value = runCatching { bundled.curriculumManifest() }.getOrNull() } }
    fun route(score: Int): Int {
        val m = manifest.value ?: return 0
        val level = m.diagnostic.routing.entries.firstOrNull { (range, _) -> val (a, b) = range.split("-").map { it.trim().toInt() }; score in a..b }?.value ?: 0
        viewModelScope.launch { prefs.setDiagnosticLevel(level); for (l in 1..level) prefs.skipGate("LEVEL_$l") }
        return level
    }
}
