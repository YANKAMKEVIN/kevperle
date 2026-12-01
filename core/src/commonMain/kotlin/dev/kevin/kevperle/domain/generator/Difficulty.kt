package dev.kevin.kevperle.domain.generator

import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kit.random.Mulberry32

/** Mesure de difficulté : part des parties gagnées par un joueur qui touche au hasard un minibus libre. */
object Difficulty {
    fun randomWinRate(
        level: Level,
        playouts: Int,
        seed: Long,
    ): Double {
        val rng = Mulberry32(seed)
        var wins = 0
        repeat(playouts) {
            var state = Rules.initial(level)
            while (state.status == Status.PLAYING) {
                val free = Rules.exitable(state)
                state = (Rules.tap(state, free[rng.nextInt(free.size)]) as MoveResult.Moved).state
            }
            if (state.status == Status.WON) wins++
        }
        return wins.toDouble() / playouts
    }
}
