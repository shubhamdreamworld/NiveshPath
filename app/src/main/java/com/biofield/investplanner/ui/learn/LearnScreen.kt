package com.biofield.investplanner.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biofield.investplanner.R
import com.biofield.investplanner.data.bundled.pick
import com.biofield.investplanner.ui.AppNav
import com.biofield.investplanner.ui.common.LazySubScreen
import com.biofield.investplanner.ui.common.LockedHint
import com.biofield.investplanner.ui.common.SectionCard
import com.biofield.investplanner.ui.nav.Diagnostic
import com.biofield.investplanner.ui.nav.Glossary
import com.biofield.investplanner.ui.nav.LessonRoute
import com.biofield.investplanner.ui.nav.ReviewQueue

@Composable
fun LearnScreen(nav: AppNav, vm: LearnViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var gateDialog by rememberSaveable { mutableStateOf<Int?>(null) }
    LazySubScreen(
        title = stringResource(R.string.tab_learn), nav = null,
        actions = { IconButton(onClick = { nav.to(Glossary) }) { Icon(Icons.Default.MenuBook, contentDescription = stringResource(R.string.glossary)) } },
    ) {
        item(key = "progress") {
            SectionCard {
                Text(stringResource(R.string.learn_progress, s.completed, s.total), style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { if (s.total == 0) 0f else s.completed / s.total.toFloat() }, modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.streakDays > 0) AssistChip(onClick = {}, label = { Text(stringResource(R.string.learn_streak, s.streakDays)) })
                    if (s.dueReviews > 0) AssistChip(onClick = { nav.to(ReviewQueue) }, label = { Text(stringResource(R.string.home_reviews_due, s.dueReviews)) })
                    if (s.diagnosticLevel < 0) AssistChip(onClick = { nav.to(Diagnostic) }, label = { Text(stringResource(R.string.learn_take_diagnostic)) })
                }
                Text(stringResource(R.string.learn_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (s.suggested.isNotEmpty()) item(key = "suggested") {
            SectionCard(title = stringResource(R.string.learn_suggested_now)) {
                s.suggested.forEach { l ->
                    TextButton(onClick = { nav.to(LessonRoute(l.id)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(l.title.pick(s.language), modifier = Modifier.fillMaxWidth()) }
                }
            }
        }
        s.levels.forEach { level ->
            val lessons = level.modules.flatMap { it.lessons }
            val done = lessons.count { s.progress[it.id]?.status == "COMPLETED" }
            val unlocked = Gates.levelUnlocked(level.id, s.levels, s.progress, s.skippedGates)
            item(key = "level_${level.id}") {
                SectionCard(title = stringResource(R.string.learn_level_title, level.id, level.title.pick(s.language)), trailing = {
                    if (!unlocked) Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.locked), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Text("$done/${lessons.size}", style = MaterialTheme.typography.labelMedium)
                }) {
                    Text(level.description.pick(s.language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(progress = { if (lessons.isEmpty()) 0f else done / lessons.size.toFloat() }, modifier = Modifier.fillMaxWidth().heightIn(min = 6.dp))
                    if (level.unlocks.isNotEmpty()) Text(stringResource(R.string.learn_unlocks, level.unlocks.map { toolName(it) }.joinToString()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    if (!unlocked) {
                        LockedHint(stringResource(R.string.learn_level_locked, level.id - 1))
                        TextButton(onClick = { gateDialog = level.id }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.learn_skip_gate)) }
                    } else {
                        level.modules.forEach { m ->
                            Text(m.title.pick(s.language), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
                            m.lessons.forEach { l ->
                                val p = s.progress[l.id]
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (p?.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Outlined.Circle, contentDescription = if (p?.status == "COMPLETED") stringResource(R.string.completed) else null, tint = if (p?.status == "COMPLETED") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline)
                                    TextButton(onClick = { nav.to(LessonRoute(l.id)) }, modifier = Modifier.weight(1f)) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(l.title.pick(s.language), style = MaterialTheme.typography.bodyMedium)
                                            Text(stringResource(R.string.lesson_minutes, l.minutes) + if (l.bodyHi == null && s.language == "hi") " · " + stringResource(R.string.english_only) else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "footer") { Text(stringResource(R.string.learn_footer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    gateDialog?.let { lvl ->
        AlertDialog(
            onDismissRequest = { gateDialog = null },
            title = { Text(stringResource(R.string.learn_skip_gate_title, lvl)) },
            text = { Text(stringResource(R.string.learn_skip_gate_body, lvl - 1)) },
            confirmButton = { TextButton(onClick = { vm.skipGate("LEVEL_$lvl"); gateDialog = null }) { Text(stringResource(R.string.learn_skip_confirm)) } },
            dismissButton = { TextButton(onClick = { gateDialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun toolName(code: String): String = when (code) {
    "NET_WORTH" -> stringResource(R.string.tool_net_worth)
    "EMERGENCY_FUND" -> stringResource(R.string.tool_emergency)
    "EXPLORE" -> stringResource(R.string.tab_explore)
    "SCREENER" -> stringResource(R.string.screener_title)
    "TEMPLATES" -> stringResource(R.string.templates_title)
    "RETIREMENT_MC" -> stringResource(R.string.tool_retirement_mc)
    "FACTOR_EXPLORER" -> stringResource(R.string.tool_factor)
    else -> code
}
