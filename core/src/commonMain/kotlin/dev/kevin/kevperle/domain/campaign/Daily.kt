package dev.kevin.kevperle.domain.campaign

import dev.kevin.kevperle.domain.generator.GenParams
import dev.kevin.kevperle.domain.generator.LevelGenerator
import dev.kevin.kevperle.domain.model.Level

/** Le collier du jour : un niveau par jour, le même pour tout le monde (la graine est le jour). */
object Daily {
    private val PARAMS = GenParams(kinds = 5, lengths = true, hidden = true, locks = 1, minMoves = 18)

    fun level(day: Long): Level = LevelGenerator.generate(PARAMS, DAY_SEED + day)

    /** Série après une victoire le jour [day], sachant la dernière victoire [lastDay] et la série [streak]. */
    fun nextStreak(
        day: Long,
        lastDay: Long,
        streak: Int,
    ): Int =
        when (day) {
            lastDay -> streak
            lastDay + 1 -> streak + 1
            else -> 1
        }

    /** Série encore vivante le jour [day] (elle tombe si un jour entier a été sauté). */
    fun liveStreak(
        day: Long,
        lastDay: Long,
        streak: Int,
    ): Int = if (day - lastDay <= 1) streak else 0

    private const val DAY_SEED = 500_000L
}
