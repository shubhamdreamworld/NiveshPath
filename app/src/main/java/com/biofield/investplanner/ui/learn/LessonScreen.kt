package com.biofield.investplanner.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.data.bundled.pick
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.EmptyState
import com.biofield.investplanner.ui.common.InfoRow
import com.biofield.investplanner.ui.common.MarkdownText
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.common.SubScreen
import com.biofield.investplanner.ui.common.formatIsoDate
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.QuizRoute

@Composable
fun LessonScreen(nav: AppNav, lessonId: String, vm: LessonViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val l = s.lesson
    SubScreen(title = l?.title?.pick(s.language) ?: stringResource(R.string.lesson), nav = nav) {
        if (l == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.lesson_minutes, l.minutes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.reviewed_on, formatIsoDate(l.reviewedOn)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (s.fallbackEnglish) Text(stringResource(R.string.lesson_english_fallback), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        MarkdownText(s.body)
        HorizontalDivider()
        if (s.glossary.isNotEmpty()) SectionCard(title = stringResource(R.string.glossary)) {
            s.glossary.forEach { g -> Text("${g.term.pick(s.language)} — ${g.definition.pick(s.language)}", style = MaterialTheme.typography.bodySmall) }
        }
        l.pairedAction?.takeIf { it.type != "NONE" }?.let { pa ->
            SectionCard(title = stringResource(R.string.lesson_paired_action)) {
                Text(stringResource(R.string.lesson_paired_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { vm.markPairedActionDone(); nav.pairedAction(pa.type) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(pa.label.pick(s.language).ifBlank { stringResource(R.string.lesson_open_tool) })
                }
                if (s.progress?.pairedActionDoneAt != null) Text(stringResource(R.string.lesson_action_done), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        if (l.quiz.isNotEmpty()) {
            val p = s.progress
            Button(onClick = { nav.to(QuizRoute(l.id)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (p?.status == "COMPLETED") stringResource(R.string.lesson_retake_quiz, p.bestScorePct) else stringResource(R.string.lesson_take_quiz, l.quiz.size))
            }
        }
        if (l.sources.isNotEmpty()) SectionCard(title = stringResource(R.string.sources)) {
            l.sources.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(stringResource(R.string.sources_offline_note), style = MaterialTheme.typography.labelSmall)
        }
        Text(stringResource(R.string.disclaimer_footer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun QuizScreen(nav: AppNav, lessonId: String, review: Boolean, vm: QuizViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val l = s.lesson
    SubScreen(title = stringResource(if (review) R.string.review_quiz else R.string.quiz), nav = nav) {
        if (l == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        if (l.quiz.isEmpty()) { EmptyState(stringResource(R.string.quiz_none), ""); return@SubScreen }
        if (s.finished) {
            SectionCard(title = stringResource(if (s.passed) R.string.quiz_passed else R.string.quiz_not_yet)) {
                Text(stringResource(R.string.quiz_score, s.correct, l.quiz.size), style = MaterialTheme.typography.headlineSmall)
                Text(if (s.passed) stringResource(R.string.quiz_next_review, s.nextReviewDays) else stringResource(R.string.quiz_retry_hint), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nav.back() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
                    if (!s.passed) TextButton(onClick = { nav.back(); nav.to(LessonRoute(l.id)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.quiz_reread)) }
                }
            }
            return@SubScreen
        }
        val q = l.quiz[s.index]
        LinearProgressIndicator(progress = { (s.index + 1) / l.quiz.size.toFloat() }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.quiz_question_n, s.index + 1, l.quiz.size), style = MaterialTheme.typography.labelMedium)
        Text(q.q.pick(s.language), style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.options.forEachIndexed { i, opt ->
                val chosen = s.chosen
                val label = opt.pick(s.language) + when {
                    chosen == null -> ""
                    i == q.answer -> "  ✓"
                    i == chosen -> "  ✗"
                    else -> ""
                }
                FilterChip(selected = chosen == i, onClick = { vm.choose(i) }, label = { Text(label, modifier = Modifier.fillMaxWidth()) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = chosen == null || chosen == i || i == q.answer)
            }
        }
        if (s.chosen != null) {
            SectionCard(title = stringResource(if (s.chosen == q.answer) R.string.quiz_correct else R.string.quiz_incorrect)) {
                Text(q.explanation.pick(s.language), style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = { vm.next() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(if (s.index + 1 >= l.quiz.size) R.string.quiz_finish else R.string.next)) }
        }
    }
}

@Composable
fun ReviewQueueScreen(nav: AppNav, vm: ReviewViewModel = hiltViewModel()) {
    val due by vm.due.collectAsStateWithLifecycle()
    val upcoming by vm.upcoming.collectAsStateWithLifecycle()
    val lang = com.biofield.investplanner.ui.theme.LocalFormat.current.language
    SubScreen(title = stringResource(R.string.review_title), nav = nav) {
        Text(stringResource(R.string.review_intro), style = MaterialTheme.typography.bodyMedium)
        if (due.isEmpty()) EmptyState(stringResource(R.string.review_none_title), stringResource(R.string.review_none_body))
        due.forEach { (p, l) ->
            SectionCard(title = l.title.pick(lang), onClick = { nav.to(QuizRoute(l.id, review = true)) }) {
                InfoRow(stringResource(R.string.review_best_score), "${p.bestScorePct}%")
                InfoRow(stringResource(R.string.review_repetitions), p.repetitions.toString())
                Text(stringResource(R.string.review_tap), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (upcoming.isNotEmpty()) {
            Text(stringResource(R.string.review_upcoming), style = MaterialTheme.typography.titleMedium)
            upcoming.forEach { (p, l) -> InfoRow(l.title.pick(lang), stringResource(R.string.review_in_days, ((p.nextReviewAt ?: 0L) - System.currentTimeMillis()) / 86_400_000L)) }
        }
        Text(stringResource(R.string.review_schedule_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GlossaryScreen(nav: AppNav, vm: GlossaryViewModel = hiltViewModel()) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val settings by vm.language.collectAsStateWithLifecycle()
    val lang = settings?.language ?: "en"
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = entries.filter { query.isBlank() || it.term.pick(lang).contains(query, true) || it.term.pick("en").contains(query, true) || it.definition.pick(lang).contains(query, true) }.sortedBy { it.term.pick(lang) }
    SubScreen(title = stringResource(R.string.glossary), nav = nav) {
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text(stringResource(R.string.search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.glossary_count, filtered.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        filtered.forEach { g ->
            SectionCard(title = g.term.pick(lang), onClick = g.lessonId?.let { id -> { nav.to(LessonRoute(id)) } }) {
                Text(g.definition.pick(lang), style = MaterialTheme.typography.bodyMedium)
                if (g.lessonId != null) Text(stringResource(R.string.glossary_open_lesson, g.lessonId), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun DiagnosticScreen(nav: AppNav, vm: DiagnosticViewModel = hiltViewModel()) {
    val m by vm.manifest.collectAsStateWithLifecycle()
    val settings by vm.language.collectAsStateWithLifecycle()
    val lang = settings?.language ?: "en"
    var answers by rememberSaveable { mutableStateOf(List(10) { -1 }) }
    var result by rememberSaveable { mutableStateOf(-1) }
    SubScreen(title = stringResource(R.string.diagnostic_title), nav = nav) {
        val d = m?.diagnostic
        if (d == null) { Text(stringResource(R.string.loading)); return@SubScreen }
        Text(stringResource(R.string.diagnostic_intro), style = MaterialTheme.typography.bodyMedium)
        if (result >= 0) {
            SectionCard(title = stringResource(R.string.diagnostic_result_title)) {
                Text(stringResource(R.string.diagnostic_result_body, result), style = MaterialTheme.typography.titleMedium)
                Button(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
            }
            return@SubScreen
        }
        d.items.take(10).forEachIndexed { qi, item ->
            SectionCard(title = "${qi + 1}. ${item.q.pick(lang)}") {
                item.options.forEachIndexed { oi, opt ->
                    FilterChip(selected = answers.getOrNull(qi) == oi, onClick = { answers = answers.toMutableList().also { if (qi < it.size) it[qi] = oi } }, label = { Text(opt.pick(lang)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
            }
        }
        val complete = d.items.take(10).indices.all { answers.getOrNull(it) != -1 }
        Button(onClick = { val score = d.items.take(10).withIndex().count { (i, it) -> answers.getOrNull(i) == it.answer }; result = vm.route(score) }, enabled = complete, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.diagnostic_submit)) }
    }
}
