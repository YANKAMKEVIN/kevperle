package dev.kevin.kevperle.domain.generator

import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Strand
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kit.random.Mulberry32

/** Paramètres d'un niveau généré. */
data class GenParams(
    /** Nombre de sortes de perles (de colliers à finir). */
    val kinds: Int,
    /** Perles par sorte quand tous les fils ont la même longueur. */
    val perKind: Int = 4,
    /** Fils de longueurs différentes : chaque collier a sa longueur, de 3 à 6 perles. */
    val lengths: Boolean = false,
    /** Fils vides au départ. */
    val spare: Int = 2,
    /** Perles cachées sous celle du bout. */
    val hidden: Boolean = false,
    /** Fils tenus par un fermoir. */
    val locks: Int = 0,
    /** Longueur minimale de la solution trouvée : en dessous, le niveau est jugé trop simple. */
    val minMoves: Int = 0,
)

/**
 * Générateur de niveaux reproductible (même graine, même niveau). Il mélange les perles sur les fils,
 * pose les fermoirs, puis garde le premier tirage que le solveur sait gagner en assez de coups.
 */
object LevelGenerator {
    private const val TRIES = 30
    private const val BUDGET = 20_000
    private const val MIN_LENGTH = 3
    private const val LENGTH_SPAN = 4
    private const val SPARE_MIN = 2
    private const val SPARE_SPAN = 3

    fun generate(
        params: GenParams,
        seed: Long,
    ): Level {
        require(params.kinds in 1..Kind.entries.size) { "Nombre de sortes invalide" }
        require(params.kinds + params.spare <= Level.MAX_STRANDS) { "Trop de fils" }
        val rng = Mulberry32(seed)
        var best: Level? = null
        var bestMoves = -1
        repeat(TRIES) {
            val level = deal(params, rng) ?: return@repeat
            val solution = Solver.solve(Rules.initial(level), BUDGET)
            if (solution.verdict != Verdict.WINNABLE) return@repeat
            if (solution.moves.size >= params.minMoves) return level
            if (solution.moves.size > bestMoves) {
                best = level
                bestMoves = solution.moves.size
            }
        }
        return best ?: error("Aucun niveau gagnable pour $params (graine $seed)")
    }

    /** Un tirage : perles mélangées sur les fils de collier, fils vides au bout, fermoirs posés. */
    internal fun deal(
        params: GenParams,
        rng: Mulberry32,
    ): Level? {
        val kinds = shuffled(Kind.entries, rng).take(params.kinds)
        val capacities = kinds.map { if (params.lengths) MIN_LENGTH + rng.nextInt(LENGTH_SPAN) else params.perKind }
        val beads = shuffled(kinds.flatMapIndexed { i, k -> List(capacities[i]) { k } }, rng)
        var at = 0
        val homes =
            shuffled(capacities, rng).map { cap ->
                Strand(cap, beads.subList(at, at + cap)).also { at += cap }
            }
        val maxCap = capacities.max()
        val spares =
            List(params.spare) {
                Strand(if (params.lengths) (SPARE_MIN + rng.nextInt(SPARE_SPAN)).coerceAtMost(maxCap) else params.perKind)
            }
        val level = Level(lock(homes, kinds, params.locks, rng) + spares, params.hidden)
        val start = Rules.initial(level)
        val tooEasy = start.necklacesDone > 0 || level.strands.any { s -> s.beads.size > 1 && s.beads.distinct().size == 1 }
        return level.takeUnless { tooEasy || Rules.validate(it) != null }
    }

    /** Pose [count] fermoirs sur des fils qui ne portent aucune perle de la sorte qui les tient. */
    private fun lock(
        strands: List<Strand>,
        kinds: List<Kind>,
        count: Int,
        rng: Mulberry32,
    ): List<Strand> {
        val result = strands.toMutableList()
        repeat(count) {
            val options =
                result.indices.flatMap { i ->
                    if (result[i].lock != null) {
                        emptyList()
                    } else {
                        kinds.filter { it !in result[i].beads && result.none { s -> s.lock == it } }.map { i to it }
                    }
                }
            if (options.isEmpty()) return result
            val (i, kind) = options[rng.nextInt(options.size)]
            result[i] = result[i].copy(lock = kind)
        }
        return result
    }

    private fun <T> shuffled(
        items: List<T>,
        rng: Mulberry32,
    ): List<T> {
        val list = items.toMutableList()
        for (i in list.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val t = list[i]
            list[i] = list[j]
            list[j] = t
        }
        return list
    }
}
