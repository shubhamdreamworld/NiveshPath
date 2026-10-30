package com.biofield.investplanner.data.bundled

import android.content.Context
import com.biofield.investplanner.calc.tax.RulePack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the versioned reference data shipped under assets/data. Everything is parsed once, off the main thread,
 * and cached for the process lifetime. There is no network path: refresh happens only via an app update.
 */
@Singleton
class BundledData @Inject constructor(@ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mutex = Mutex()
    private val cache = HashMap<String, Any>()

    private suspend fun <T> load(key: String, parse: (String) -> T): T = mutex.withLock {
        @Suppress("UNCHECKED_CAST")
        cache[key]?.let { return it as T }
        val parsed = withContext(Dispatchers.IO) { parse(readAsset(key)) }
        cache[key] = parsed as Any
        parsed
    }

    fun readAsset(path: String): String = context.assets.open("data/$path").bufferedReader().use { it.readText() }

    suspend fun manifest(): DataManifest = load("manifest.json") { json.decodeFromString(DataManifest.serializer(), it) }
    suspend fun rulePack(fy: String): RulePack = load("rulepacks/FY$fy.json") { json.decodeFromString(RulePack.serializer(), it) }
    suspend fun instruments(): InstrumentsFile = load("instruments.json") { json.decodeFromString(InstrumentsFile.serializer(), it) }
    suspend fun marketContext(): MarketContextFile = load("market_context.json") { json.decodeFromString(MarketContextFile.serializer(), it) }
    suspend fun mfCategories(): MfCategoriesFile = load("mf_categories.json") { json.decodeFromString(MfCategoriesFile.serializer(), it) }
    suspend fun templates(): TemplatesFile = load("templates.json") { json.decodeFromString(TemplatesFile.serializer(), it) }
    suspend fun checklists(): ChecklistsFile = load("checklists.json") { json.decodeFromString(ChecklistsFile.serializer(), it) }
    suspend fun disclaimers(): DisclaimersFile = load("disclaimers.json") { json.decodeFromString(DisclaimersFile.serializer(), it) }
    suspend fun curriculumManifest(): CurriculumManifest = load("curriculum/manifest.json") { json.decodeFromString(CurriculumManifest.serializer(), it) }

    suspend fun levels(): List<Level> = load("__levels") {
        val m = json.decodeFromString(CurriculumManifest.serializer(), readAsset("curriculum/manifest.json"))
        m.levelFiles.mapNotNull { f -> runCatching { json.decodeFromString(Level.serializer(), readAsset("curriculum/$f")) }.getOrNull() }.sortedBy { it.id }
    }

    suspend fun allLessons(): List<Lesson> = levels().flatMap { l -> l.modules.flatMap { it.lessons } }
    suspend fun lesson(id: String): Lesson? = allLessons().firstOrNull { it.id == id }
    suspend fun levelOf(lessonId: String): Level? = levels().firstOrNull { l -> l.modules.any { m -> m.lessons.any { it.id == lessonId } } }
    suspend fun glossary(): List<GlossaryEntry> = levels().flatMap { it.glossary }

    /** Lesson body; falls back to English when the Hindi body is missing. Returns (markdown, isFallback). */
    suspend fun lessonBody(lesson: Lesson, lang: String): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        if (lang == "hi" && lesson.bodyHi != null) {
            runCatching { readAsset("curriculum/${lesson.bodyHi}") }.getOrNull()?.let { return@withContext it to false }
        }
        val en = runCatching { readAsset("curriculum/${lesson.body}") }.getOrElse { "Lesson body not found." }
        en to (lang != "en")
    }

    /** Human-readable "Data as of" for a given asset, with a staleness flag computed from the manifest cadence. */
    suspend fun stamp(assetName: String, today: LocalDate = LocalDate.now()): DataStamp {
        val m = manifest()
        val a = m.assets.firstOrNull { it.name == assetName }
        val asOf = a?.asOf ?: m.asOfDate
        val stale = a?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.parse(it.asOf), today) > it.cadenceDays }.getOrDefault(false) } ?: false
        return DataStamp(asOf, m.datasetVersion, stale, a?.sources ?: emptyList())
    }
}

data class DataStamp(val asOf: String, val datasetVersion: String, val stale: Boolean, val sources: List<String>)
