package com.biofield.investplanner.calc

/**
 * Eight Grable–Lytton-style items, each answered 1–4 (higher = more tolerance), scored to a 1–5 band.
 * Capacity (horizon, income stability) is combined as a cap: the final band never exceeds the capacity band.
 * Framed as educational; limitations are disclosed on screen (Reg. 16(c) spirit).
 */
object RiskScore {
    const val ITEMS = 8
    const val MIN_PER_ITEM = 1
    const val MAX_PER_ITEM = 4

    fun toleranceScore(answers: List<Int>): Int = answers.take(ITEMS).sumOf { it.coerceIn(MIN_PER_ITEM, MAX_PER_ITEM) }

    /** 8–32 → band 1..5. */
    fun toleranceBand(score: Int): Int = when {
        score <= 12 -> 1
        score <= 17 -> 2
        score <= 22 -> 3
        score <= 27 -> 4
        else -> 5
    }

    /** Capacity band from horizon in years and income stability (1 = unstable, 3 = very stable). */
    fun capacityBand(horizonYears: Int, incomeStability: Int): Int {
        val h = when {
            horizonYears < 3 -> 1
            horizonYears < 5 -> 2
            horizonYears < 10 -> 3
            horizonYears < 15 -> 4
            else -> 5
        }
        val s = incomeStability.coerceIn(1, 3)
        return (h - (3 - s)).coerceIn(1, 5)
    }

    fun finalBand(answers: List<Int>, horizonYears: Int, incomeStability: Int): Int =
        minOf(toleranceBand(toleranceScore(answers)), capacityBand(horizonYears, incomeStability))

    fun bandLabel(band: Int): String = when (band) {
        1 -> "Very cautious"
        2 -> "Cautious"
        3 -> "Balanced"
        4 -> "Growth-oriented"
        else -> "Aggressive"
    }
}
