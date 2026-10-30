package com.biofield.investplanner.calc

enum class AssetClass(val displayName: String) {
    EQUITY("Equity"), DEBT("Debt"), CASH("Cash & liquid"), GOLD("Gold"), REAL_ESTATE("Real estate"), RETIREMENT("EPF / PPF / NPS"), OTHER("Other")
}

data class AllocationSlice(val assetClass: AssetClass, val value: Double, val pct: Double)

data class DriftRow(val assetClass: AssetClass, val currentPct: Double, val targetPct: Double) {
    val driftPp: Double get() = currentPct - targetPct
}

object AllocationCalculator {
    fun allocation(valuesByClass: Map<AssetClass, Double>): List<AllocationSlice> {
        val positive = valuesByClass.filterValues { it > 0 }
        val total = positive.values.sum()
        if (total <= 0) return emptyList()
        return positive.map { (k, v) -> AllocationSlice(k, v, v / total * 100.0) }.sortedByDescending { it.value }
    }

    /** Drift of current allocation vs a target map (percent by class). Classes absent from target count as 0% target. */
    fun drift(current: List<AllocationSlice>, targetPct: Map<AssetClass, Double>): List<DriftRow> {
        val classes = (current.map { it.assetClass } + targetPct.keys).toSet()
        return classes.map { c ->
            DriftRow(c, current.firstOrNull { it.assetClass == c }?.pct ?: 0.0, targetPct[c] ?: 0.0)
        }.sortedByDescending { kotlin.math.abs(it.driftPp) }
    }

    /** Largest absolute drift in percentage points, used to decide whether to surface the rebalancing lesson. */
    fun maxDrift(rows: List<DriftRow>): Double = rows.maxOfOrNull { kotlin.math.abs(it.driftPp) } ?: 0.0
}

/** Net worth = assets − liabilities, never NaN. */
object NetWorth {
    fun compute(assets: Double, liabilities: Double): Double =
        (assets.takeIf { it.isFinite() } ?: 0.0) - (liabilities.takeIf { it.isFinite() } ?: 0.0)
}

/** Percentile of a value within a bundled history; null when the history is empty ("pending licence"). */
object PercentileCalculator {
    fun percentile(value: Double, history: List<Double>): Double? {
        if (history.isEmpty()) return null
        val below = history.count { it < value }
        val equal = history.count { it == value }
        return (below + 0.5 * equal) / history.size * 100.0
    }
}
