package com.biofield.investplanner.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.biofield.investplanner.R
import com.biofield.investplanner.calc.Assumptions
import com.biofield.investplanner.calc.Money
import com.biofield.investplanner.calc.Scenario
import com.biofield.investplanner.ui.theme.LocalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Single source of truth for the version shown in data stamps and exports (from Gradle versionName). */
const val APP_VERSION: String = com.biofield.investplanner.BuildConfig.VERSION_NAME

/** Rupee text honouring the user's grouping choice and the hidden-balances toggle. */
@Composable
fun rupees(value: Double, compact: Boolean = false, decimals: Int = 0): String {
    val f = LocalFormat.current
    if (f.hideBalances) return "₹••••"
    return if (compact) Money.compact(value, f.indianGrouping) else Money.full(value, f.indianGrouping, decimals)
}

fun formatDate(epochDay: Long?): String =
    epochDay?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) } ?: "—"

fun formatIsoDate(iso: String?): String = iso?.let { runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }.getOrDefault(it) } ?: "—"

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Card(modifier = m, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null || trailing != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    trailing?.invoke()
                }
            }
            content()
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, emphasis: Boolean = false) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = if (emphasis) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
    }
}

/** "Data as of <date> · bundled with app v1.0.0 · refresh via app update" — mandatory on every bundled figure. */
@Composable
fun DataStamp(asOf: String, stale: Boolean = false, modifier: Modifier = Modifier, source: String? = null) {
    Column(modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.data_stamp, formatIsoDate(asOf), APP_VERSION),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (source != null) Text(stringResource(R.string.source_label, source), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (stale) Text(stringResource(R.string.data_stale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
    }
}

/**
 * Gentle banner shown once the bundled dataset's `validUntil` date has passed (DataValidity). Below the date it
 * renders a one-line "valid until" label so the user always knows the figures have an expiry.
 */
@Composable
fun DataExpiryBanner(validUntil: String?, modifier: Modifier = Modifier, today: java.time.LocalDate = java.time.LocalDate.now()) {
    val status = com.biofield.investplanner.calc.DataValidity.check(validUntil, today)
    if (status.validUntil == null) return
    if (status.expired) {
        Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
            Text(
                stringResource(R.string.data_expired_banner, formatIsoDate(validUntil)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    } else {
        Text(stringResource(R.string.data_valid_until, formatIsoDate(validUntil)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
    }
}

/** Persistent educational footer for every Explore screen. */
@Composable
fun DisclaimerFooter(modifier: Modifier = Modifier, extra: String? = null) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(stringResource(R.string.disclaimer_footer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (extra != null) Text(extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ConventionTag(text: String = stringResource(R.string.convention_tag)) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
}

@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionLabel != null && onAction != null) TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
    }
}

@Composable
fun MoneyField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, supporting: String? = null, isError: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> if (s.isEmpty() || s.matches(Regex("^-?\\d{0,12}(\\.\\d{0,2})?$"))) onValueChange(s) },
        label = { Text(label) },
        prefix = { Text("₹") },
        singleLine = true,
        isError = isError,
        supportingText = supporting?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun NumberField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, suffix: String? = null, supporting: String? = null, decimal: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> if (s.isEmpty() || s.matches(Regex(if (decimal) "^-?\\d{0,9}(\\.\\d{0,4})?$" else "^\\d{0,9}$"))) onValueChange(s) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        supportingText = supporting?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun LabeledSlider(label: String, value: Float, onValueChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, steps: Int = 0, valueText: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range, steps = steps, modifier = Modifier.semantics { contentDescription = "$label: $valueText" })
    }
}

@Composable
fun NominalRealToggle(real: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        SegmentedButton(selected = !real, onClick = { onChange(false) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.nominal)) }
        SegmentedButton(selected = real, onClick = { onChange(true) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.real_today_rupees)) }
    }
}

@Composable
fun ScenarioChips(selected: Scenario, onSelect: (Scenario) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Scenario.entries.forEach { s ->
            FilterChip(selected = s == selected, onClick = { onSelect(s) }, label = {
                Text(when (s) { Scenario.CONSERVATIVE -> stringResource(R.string.scenario_conservative); Scenario.BASE -> stringResource(R.string.scenario_base); Scenario.OPTIMISTIC -> stringResource(R.string.scenario_optimistic) })
            }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

@Composable
fun GoalProgressBar(fraction: Double, label: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp).semantics { contentDescription = label },
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Persistent chip + bottom sheet listing every assumption with its default, source and review date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssumptionsChip(a: Assumptions, reviewedOn: String = "2026-10-23", extraRows: List<Pair<String, String>> = emptyList(), onEdit: (() -> Unit)? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    AssistChip(
        onClick = { open = true },
        label = { Text(stringResource(R.string.assumptions_chip, a.equityPct, a.lockedDebtPct, a.inflationPct)) },
        leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
        modifier = Modifier.heightIn(min = 48.dp),
    )
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.assumptions_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.assumptions_intro), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                InfoRow(stringResource(R.string.a_equity), Money.pct(a.equityPct) + " (10–12% convention)")
                InfoRow(stringResource(R.string.a_locked_debt), Money.pct(a.lockedDebtPct, 2) + " (PPF 7.1 · NSC 7.7 · EPF 8.25)")
                InfoRow(stringResource(R.string.a_liquid), Money.pct(a.liquidPct, 2) + " (repo 5.50%)")
                InfoRow(stringResource(R.string.a_gold), Money.pct(a.goldPct) + " (range, not a point)")
                InfoRow(stringResource(R.string.a_inflation), Money.pct(a.inflationPct) + " (CPI 5.54% Sep 2026)")
                InfoRow(stringResource(R.string.a_step_up), Money.pct(a.stepUpPct))
                InfoRow(stringResource(R.string.a_swr), Money.pct(a.swrPct, 2) + " (3–3.5% India)")
                InfoRow(stringResource(R.string.a_spread), "−${Money.pct(a.spreadDownPp)} / +${Money.pct(a.spreadUpPp)}")
                extraRows.forEach { (k, v) -> InfoRow(k, v) }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text(stringResource(R.string.assumptions_sources), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.reviewed_on, formatIsoDate(reviewedOn)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (onEdit != null) TextButton(onClick = { open = false; onEdit() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit_assumptions)) }
            }
        }
    }
}

@Composable
fun LockedHint(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ColorDot(color: Color, size: Int = 10) {
    Box(Modifier.size(size.dp).background(color, RoundedCornerShape(50)))
}

/** Minimal Markdown renderer for bundled lessons: headings, paragraphs, bullets, numbered lists, callouts, bold/italic. */
@Composable
fun MarkdownText(markdown: String, modifier: Modifier = Modifier) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> Text(
                    b.text, style = when (b.level) { 1 -> MaterialTheme.typography.headlineSmall; 2 -> MaterialTheme.typography.titleLarge; else -> MaterialTheme.typography.titleMedium },
                    modifier = Modifier.padding(top = if (b.level <= 2) 8.dp else 2.dp),
                )
                is MdBlock.Paragraph -> Text(inlineMarkdown(b.text), style = MaterialTheme.typography.bodyLarge)
                is MdBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    b.items.forEachIndexed { i, item ->
                        Row {
                            Text(if (b.ordered) "${i + 1}." else "•", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(24.dp))
                            Text(inlineMarkdown(item), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
                is MdBlock.Callout -> Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(inlineMarkdown(b.text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}

sealed class MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
    data class Bullets(val items: List<String>, val ordered: Boolean) : MdBlock()
    data class Callout(val text: String) : MdBlock()
}

fun parseMarkdown(md: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val para = StringBuilder()
    var bullets: MutableList<String>? = null
    var ordered = false
    fun flushPara() { if (para.isNotBlank()) { out += MdBlock.Paragraph(para.toString().trim()); }; para.setLength(0) }
    fun flushBullets() { bullets?.let { if (it.isNotEmpty()) out += MdBlock.Bullets(it.toList(), ordered) }; bullets = null }
    for (raw in md.lines()) {
        val line = raw.trimEnd()
        val t = line.trim()
        when {
            t.isEmpty() -> { flushPara(); flushBullets() }
            t.startsWith("#") -> { flushPara(); flushBullets(); val level = t.takeWhile { it == '#' }.length; out += MdBlock.Heading(level.coerceIn(1, 4), t.trimStart('#').trim()) }
            t.startsWith("- ") || t.startsWith("* ") -> { flushPara(); if (bullets == null || ordered) { flushBullets(); bullets = mutableListOf(); ordered = false }; bullets!!.add(t.substring(2).trim()) }
            Regex("^\\d+[.)] ").containsMatchIn(t) -> { flushPara(); if (bullets == null || !ordered) { flushBullets(); bullets = mutableListOf(); ordered = true }; bullets!!.add(t.replaceFirst(Regex("^\\d+[.)] "), "").trim()) }
            t.startsWith(">") -> { flushPara(); flushBullets(); out += MdBlock.Callout(t.trimStart('>').trim()) }
            else -> { flushBullets(); if (para.isNotEmpty()) para.append(' '); para.append(t) }
        }
    }
    flushPara(); flushBullets()
    return out
}

fun inlineMarkdown(text: String): androidx.compose.ui.text.AnnotatedString {
    val b = androidx.compose.ui.text.AnnotatedString.Builder()
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > 0) { b.pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); b.append(text.substring(i + 2, end)); b.pop(); i = end + 2 } else { b.append("**"); i += 2 }
            }
            text[i] == '*' && i + 1 < text.length && text[i + 1] != ' ' -> {
                val end = text.indexOf('*', i + 1)
                if (end > 0) { b.pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)); b.append(text.substring(i + 1, end)); b.pop(); i = end + 1 } else { b.append('*'); i++ }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > 0) { b.pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)); b.append(text.substring(i + 1, end)); b.pop(); i = end + 1 } else { b.append('`'); i++ }
            }
            else -> { b.append(text[i]); i++ }
        }
    }
    return b.toAnnotatedString()
}
