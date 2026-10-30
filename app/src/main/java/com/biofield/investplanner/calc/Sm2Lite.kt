package com.biofield.investplanner.calc

/**
 * SM-2-lite spaced-repetition scheduler. First intervals follow the roadmap's refresher schedule
 * (≈1 week, ≈4 weeks), then grow by the ease factor (≈12 weeks, then longer); a failed review resets.
 */
object Sm2Lite {
    data class Card(val repetitions: Int = 0, val intervalDays: Int = 0, val ease: Double = 2.5)

    const val MIN_EASE = 1.3
    private const val FIRST_INTERVAL = 7
    private const val SECOND_INTERVAL = 28

    /** [quality] 0–5 (≥3 = recalled). Returns the updated card. */
    fun review(card: Card, quality: Int): Card {
        val q = quality.coerceIn(0, 5)
        val newEase = maxOf(MIN_EASE, card.ease + 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        if (q < 3) return Card(repetitions = 0, intervalDays = 1, ease = newEase)
        val reps = card.repetitions + 1
        val interval = when (reps) {
            1 -> FIRST_INTERVAL
            2 -> SECOND_INTERVAL
            else -> Math.round(card.intervalDays * newEase).toInt().coerceAtLeast(SECOND_INTERVAL + 1)
        }
        return Card(repetitions = reps, intervalDays = minOf(interval, 600), ease = newEase)
    }

    /** Map a quiz score fraction (0..1) to an SM-2 quality grade. */
    fun qualityFromScore(fraction: Double): Int = when {
        fraction >= 0.999 -> 5
        fraction >= 0.8 -> 4
        fraction >= 0.6 -> 3
        fraction >= 0.4 -> 2
        fraction >= 0.2 -> 1
        else -> 0
    }
}
