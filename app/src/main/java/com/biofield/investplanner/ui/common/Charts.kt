package com.biofield.investplanner.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.biofield.investplanner.calc.AssetClass

/** Calm categorical palette: muted, consistent across light/dark. Positive progress uses secondary; no red for declines. */
@Composable
fun assetColor(c: AssetClass): Color = when (c) {
    AssetClass.EQUITY -> MaterialTheme.colorScheme.primary
    AssetClass.DEBT -> MaterialTheme.colorScheme.tertiary
    AssetClass.CASH -> MaterialTheme.colorScheme.outline
    // Fixed hues get lighter variants on dark surfaces so legend dots and slices keep contrast.
    AssetClass.GOLD -> if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFE0B84A) else Color(0xFFB8860B)
    AssetClass.REAL_ESTATE -> if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFC49A8E) else Color(0xFF7B5E57)
    AssetClass.RETIREMENT -> MaterialTheme.colorScheme.secondary
    AssetClass.OTHER -> MaterialTheme.colorScheme.surfaceVariant
}

data class DonutSlice(val label: String, val value: Double, val color: Color)

@Composable
fun DonutChart(slices: List<DonutSlice>, description: String, modifier: Modifier = Modifier, centerText: String? = null) {
    val total = slices.sumOf { it.value }.takeIf { it > 0 } ?: 1.0
    Row(modifier.fillMaxWidth().semantics { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(132.dp)) {
            val stroke = 22.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            var start = -90f
            slices.forEach { s ->
                val sweep = (s.value / total * 360.0).toFloat()
                drawArc(s.color, start, maxOf(0f, sweep - 1.5f), false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (centerText != null) Text(centerText, style = MaterialTheme.typography.titleMedium)
            slices.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorDot(s.color)
                    Spacer(Modifier.width(8.dp))
                    Text("${s.label}  ${"%.0f".format(s.value / total * 100)}%", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** Fan chart: median line, dark middle-50% band, light 10–90% band. Values already in display units (nominal or real). */
@Composable
fun FanChart(
    p10: DoubleArray, p25: DoubleArray, p50: DoubleArray, p75: DoubleArray, p90: DoubleArray,
    modifier: Modifier = Modifier,
    target: Double? = null,
    description: String,
    yLabel: (Double) -> String,
) {
    val n = p50.size
    if (n == 0) return
    val maxV = maxOf(p90.maxOrNull() ?: 0.0, target ?: 0.0).takeIf { it > 0 } ?: 1.0
    val band = MaterialTheme.colorScheme.primary
    val median = MaterialTheme.colorScheme.onSurface
    val targetColor = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = description }) {
            val w = size.width; val h = size.height
            fun x(i: Int) = if (n == 1) w else i.toFloat() / (n - 1) * w
            fun y(v: Double) = (h - (v / maxV * h).toFloat()).coerceIn(0f, h)
            for (g in 1..3) drawLine(grid, Offset(0f, h * g / 4), Offset(w, h * g / 4), 1f)
            fun bandPath(lo: DoubleArray, hi: DoubleArray): Path = Path().apply {
                moveTo(x(0), y(lo[0]))
                for (i in 1 until n) lineTo(x(i), y(lo[i]))
                for (i in n - 1 downTo 0) lineTo(x(i), y(hi[i]))
                close()
            }
            drawPath(bandPath(p10, p90), band.copy(alpha = 0.18f))
            drawPath(bandPath(p25, p75), band.copy(alpha = 0.38f))
            val medPath = Path().apply { moveTo(x(0), y(p50[0])); for (i in 1 until n) lineTo(x(i), y(p50[i])) }
            drawPath(medPath, median, style = Stroke(3f))
            if (target != null && target > 0) {
                val ty = y(target)
                var sx = 0f
                while (sx < w) { drawLine(targetColor, Offset(sx, ty), Offset(minOf(sx + 12f, w), ty), 3f); sx += 20f }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(yLabel(p10.last()), style = MaterialTheme.typography.labelSmall)
            Text(yLabel(p50.last()), style = MaterialTheme.typography.labelSmall)
            Text(yLabel(p90.last()), style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Simple multi-series line chart (e.g., three scenarios or net-worth timeline). */
@Composable
fun LineChart(series: List<Pair<DoubleArray, Color>>, description: String, yLabel: (Double) -> String, modifier: Modifier = Modifier, target: Double? = null, xLabels: Pair<String, String>? = null) {
    val n = series.maxOfOrNull { it.first.size } ?: 0
    if (n == 0) return
    val maxV = maxOf(series.maxOf { it.first.maxOrNull() ?: 0.0 }, target ?: 0.0).takeIf { it > 0 } ?: 1.0
    val minV = minOf(series.minOf { it.first.minOrNull() ?: 0.0 }, 0.0)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val targetColor = MaterialTheme.colorScheme.secondary
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
            val w = size.width; val h = size.height
            val range = (maxV - minV).takeIf { it > 0 } ?: 1.0
            fun y(v: Double) = (h - ((v - minV) / range * h).toFloat()).coerceIn(0f, h)
            for (g in 1..3) drawLine(grid, Offset(0f, h * g / 4), Offset(w, h * g / 4), 1f)
            series.forEach { (arr, color) ->
                if (arr.size < 2) return@forEach
                fun x(i: Int) = i.toFloat() / (arr.size - 1) * w
                val p = Path().apply { moveTo(x(0), y(arr[0])); for (i in 1 until arr.size) lineTo(x(i), y(arr[i])) }
                drawPath(p, color, style = Stroke(3f))
            }
            if (target != null && target > 0) {
                val ty = y(target); var sx = 0f
                while (sx < w) { drawLine(targetColor, Offset(sx, ty), Offset(minOf(sx + 12f, w), ty), 3f); sx += 20f }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(xLabels?.first ?: yLabel(minV), style = MaterialTheme.typography.labelSmall)
            Text(xLabels?.second ?: yLabel(maxV), style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Horizontal bars with labels (allocation vs target, EPF year-wise, etc.). */
@Composable
fun BarRows(rows: List<Triple<String, Double, Color>>, valueLabel: (Double) -> String, description: String, modifier: Modifier = Modifier) {
    val maxV = rows.maxOfOrNull { kotlin.math.abs(it.second) }?.takeIf { it > 0 } ?: 1.0
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (label, v, color) ->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Text(valueLabel(v), style = MaterialTheme.typography.bodySmall)
                }
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    drawRoundRect(track, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f))
                    val frac = (kotlin.math.abs(v) / maxV).toFloat().coerceIn(0f, 1f)
                    drawRoundRect(color, size = Size(size.width * frac, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f))
                }
            }
        }
    }
}
