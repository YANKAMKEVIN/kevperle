package dev.kevin.kevperle.outils

import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.generator.LevelGenerator
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kit.random.Mulberry32

/**
 * Outil (hors tests) : pour chaque niveau généré de la campagne, cherche la première graine dont le
 * tirage est gagnable et dont la solution tombe dans la fourchette visée ([Campaign.target]).
 *
 *     CHOISIR_GRAINES=1 ./gradlew :core:jvmTest --tests '*ChoisirGraines*'
 *
 * puis recopier le tableau affiché dans `Campaign.SEEDS`.
 */
class ChoisirGraines {
    @kotlin.test.Test
    fun choisir() {
        if (System.getenv("CHOISIR_GRAINES") == null) return
        val seeds = LongArray(Campaign.LEVELS)
        for (n in FIRST..Campaign.LEVELS) {
            val params = Campaign.params(n)
            val target = Campaign.target(n)
            var seed = n * STRIDE
            while (true) {
                val level = LevelGenerator.deal(params, Mulberry32(seed))
                val solution = level?.let { Solver.solve(Rules.initial(it), BUDGET) }
                if (solution?.verdict == Verdict.WINNABLE && solution.moves.size in target) {
                    println("niveau $n : graine $seed, ${params.kinds} sortes, ${solution.moves.size} coups, ${solution.nodes} nœuds")
                    break
                }
                seed++
            }
            seeds[n - 1] = seed
        }
        println(seeds.joinToString(",\n", "longArrayOf(\n", ",\n)"))
    }

    private companion object {
        const val FIRST = 5
        const val STRIDE = 1000L
        const val BUDGET = 40_000
    }
}
