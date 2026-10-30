package com.biofield.investplanner.data

import com.biofield.investplanner.calc.tax.RulePack
import com.biofield.investplanner.data.bundled.ChecklistsFile
import com.biofield.investplanner.data.bundled.CurriculumManifest
import com.biofield.investplanner.data.bundled.DataManifest
import com.biofield.investplanner.data.bundled.DisclaimersFile
import com.biofield.investplanner.data.bundled.InstrumentsFile
import com.biofield.investplanner.data.bundled.Level
import com.biofield.investplanner.data.bundled.MarketContextFile
import com.biofield.investplanner.data.bundled.MfCategoriesFile
import com.biofield.investplanner.data.bundled.TemplatesFile
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every bundled JSON asset must parse with the production models, and the curriculum must be internally consistent. */
class BundledAssetsTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val root: File = listOf(File("src/main/assets/data"), File("app/src/main/assets/data")).first { it.exists() }
    private fun read(path: String) = File(root, path).readText()

    @Test fun `manifest and every listed asset parse`() {
        val m = json.decodeFromString(DataManifest.serializer(), read("manifest.json"))
        assertTrue(m.assets.isNotEmpty())
        for (a in m.assets) assertTrue("missing ${a.name}", File(root, a.name).exists())
        json.decodeFromString(RulePack.serializer(), read("rulepacks/FY2025-26.json"))
        json.decodeFromString(RulePack.serializer(), read("rulepacks/FY2026-27.json"))
        val instruments = json.decodeFromString(InstrumentsFile.serializer(), read("instruments.json"))
        assertTrue(instruments.items.size >= 20)
        assertTrue(instruments.items.all { it.sourceUrl.startsWith("http") })
        val market = json.decodeFromString(MarketContextFile.serializer(), read("market_context.json"))
        assertTrue(market.tiles.any { it.value == null }) // honest "not available" tiles exist
        val cats = json.decodeFromString(MfCategoriesFile.serializer(), read("mf_categories.json"))
        assertEquals(37, cats.categories.size) // 36 SEBI slots; Balanced and Aggressive Hybrid are alternatives, both listed
        assertEquals(cats.categories.size, cats.categories.map { it.id }.toSet().size)
        val templates = json.decodeFromString(TemplatesFile.serializer(), read("templates.json"))
        for (h in templates.horizons) for (b in 1..5) { val r = h.bands[b.toString()]; assertTrue("band $b in ${h.id}", r != null && r.containsKey("equity")) }
        val checklists = json.decodeFromString(ChecklistsFile.serializer(), read("checklists.json"))
        assertTrue(checklists.scamSignals.isNotEmpty() && checklists.reminderSeeds.isNotEmpty())
        json.decodeFromString(DisclaimersFile.serializer(), read("disclaimers.json"))
    }

    @Test fun `curriculum levels parse and are consistent`() {
        val cm = json.decodeFromString(CurriculumManifest.serializer(), read("curriculum/manifest.json"))
        assertEquals(10, cm.diagnostic.items.size)
        val levels = cm.levelFiles.map { json.decodeFromString(Level.serializer(), read("curriculum/$it")) }
        assertEquals(listOf(0, 1, 2, 3, 4, 5), levels.map { it.id })
        val ids = mutableSetOf<String>()
        var lessons = 0
        for (l in levels) {
            val ls = l.modules.flatMap { it.lessons }
            assertTrue("level ${l.id} has ${ls.size} lessons", ls.size in 5..8)
            for (x in ls) {
                lessons++
                assertTrue("duplicate ${x.id}", ids.add(x.id))
                assertTrue("body missing for ${x.id}", File(root, "curriculum/${x.body}").exists())
                x.bodyHi?.let { assertTrue("hi body missing for ${x.id}", File(root, "curriculum/$it").exists()) }
                assertTrue("${x.id} needs 3–5 quiz items", x.quiz.size in 3..5)
                for (q in x.quiz) assertTrue("${x.id} answer index", q.answer in q.options.indices)
                assertFalse("${x.id} must have an English title", x.title["en"].isNullOrBlank())
                assertTrue("${x.id} reviewedOn", x.reviewedOn.isNotBlank())
                assertTrue("${x.id} needs sources", x.sources.isNotEmpty())
                val words = File(root, "curriculum/${x.body}").readText().split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
                assertTrue("${x.id} body has $words words", words in 250..900)
            }
            for (g in l.glossary) assertTrue("glossary lessonId ${g.lessonId}", g.lessonId == null || g.lessonId in ids || levels.any { lv -> lv.modules.any { m -> m.lessons.any { it.id == g.lessonId } } })
        }
        assertTrue("total lessons $lessons", lessons >= 36)
        // Levels 0–3 are bilingual: body, title, every quiz question/option/explanation and the paired action.
        for (l in levels.filter { it.id <= 3 }) for (x in l.modules.flatMap { it.lessons }) {
            assertTrue("${x.id} needs a Hindi body", x.bodyHi != null)
            assertFalse("${x.id} needs a Hindi title", x.title["hi"].isNullOrBlank())
            val hiWords = File(root, "curriculum/${x.bodyHi}").readText().split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
            assertTrue("${x.id} Hindi body has $hiWords words", hiWords in 250..1100)
            for ((i, q) in x.quiz.withIndex()) {
                assertFalse("${x.id} quiz $i needs a Hindi question", q.q["hi"].isNullOrBlank())
                assertTrue("${x.id} quiz $i needs Hindi options", q.options.all { !it["hi"].isNullOrBlank() })
                assertFalse("${x.id} quiz $i needs a Hindi explanation", q.explanation["hi"].isNullOrBlank())
            }
            x.pairedAction?.let { assertFalse("${x.id} paired action needs Hindi", it.label["hi"].isNullOrBlank()) }
        }
    }

    @Test fun `data manifest carries a validUntil date that matches the small-savings rate period`() {
        val m = json.decodeFromString(DataManifest.serializer(), read("manifest.json"))
        val until = m.validUntil
        assertTrue("validUntil missing", !until.isNullOrBlank())
        java.time.LocalDate.parse(until)
        val instruments = json.decodeFromString(InstrumentsFile.serializer(), read("instruments.json"))
        // The quarterly small-savings schemes (PPF, SSY, SCSS, NSC, KVP, POMIS, POTD) share one notified period; the
        // dataset is valid until that quarter ends. EPF (financial-year rate) and RBI rows carry their own periods.
        val smallSavings = setOf("PPF", "SSY", "SCSS", "NSC", "KVP", "POMIS")
        val periodEnds = instruments.items.filter { it.code in smallSavings || it.code.startsWith("POTD") }
            .mapNotNull { it.ratePeriod?.substringAfter("/", "") }.filter { it.isNotBlank() }.toSet()
        assertEquals("small-savings rate periods $periodEnds should end on validUntil", setOf(until), periodEnds)
        assertFalse(com.biofield.investplanner.calc.DataValidity.isExpired(until, java.time.LocalDate.parse(m.asOfDate)))
    }

    @Test fun `no lesson body names a fund house as a recommendation phrase`() {
        val bodies = File(root, "curriculum/en").listFiles()!!.map { it.readText().lowercase() }
        val banned = listOf("we recommend", "you should buy", "best fund to", "top funds to buy", "will double your")
        for (b in bodies) for (p in banned) assertFalse("found '$p'", b.contains(p))
    }
}
