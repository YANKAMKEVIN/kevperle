package dev.kevin.kevperle.domain

import dev.kevin.kevperle.A
import dev.kevin.kevperle.B
import dev.kevin.kevperle.C
import dev.kevin.kevperle.DEAD_TRAP
import dev.kevin.kevperle.LOCKED
import dev.kevin.kevperle.MIXED
import dev.kevin.kevperle.TRAP
import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kevperle.play
import dev.kevin.kevperle.strand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SolverTest {
    private fun replay(
        state: GameState,
        moves: List<Move>,
    ): GameState = moves.fold(state) { s, m -> (Rules.move(s, m) as MoveResult.Moved).state }

    @Test
    fun `la solution trouvee gagne vraiment`() {
        for (level in listOf(MIXED, LOCKED, TRAP, DEAD_TRAP)) {
            val start = Rules.initial(level)
            val solution = Solver.solve(start)
            assertEquals(Verdict.WINNABLE, solution.verdict, "$level")
            assertEquals(Status.WON, replay(start, solution.moves).status)
        }
    }

    @Test
    fun `le piege et l'impasse sont reconnus`() {
        assertEquals(Verdict.DEAD, Solver.solve(Rules.initial(TRAP).play(0 to 2)).verdict)
        val dead = Solver.solve(Rules.initial(DEAD_TRAP).play(0 to 2))
        assertEquals(Verdict.DEAD, dead.verdict)
        assertTrue(dead.nodes > 1)
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(DEAD_TRAP).play(1 to 2)).verdict)
    }

    @Test
    fun `une partie finie se juge sans chercher`() {
        val won = Rules.initial(TRAP).play(1 to 2, 1 to 2, 0 to 1)
        assertEquals(Verdict.WINNABLE, Solver.solve(won).verdict)
        assertEquals(0, Solver.solve(won).nodes)
    }

    @Test
    fun `sans budget - pas de verdict`() {
        assertEquals(Verdict.UNKNOWN, Solver.solve(Rules.initial(Campaign.level(LATE)), budget = 1).verdict)
    }

    @Test
    fun `les fils interchangeables ne sont essayes qu'une fois`() {
        // Quatre fils vides identiques : prendre l'un ou l'autre revient au même.
        val level = Level(listOf(strand(3, A, B, C), strand(3, C, B, A), strand(3, B, A, C), strand(3), strand(3), strand(3)))
        val solution = Solver.solve(Rules.initial(level))
        assertEquals(Verdict.WINNABLE, solution.verdict)
        assertEquals(Status.WON, replay(Rules.initial(level), solution.moves).status)
    }

    @Test
    fun `les niveaux de la campagne se resolvent vite`() {
        for (n in listOf(1, 4, 12, 25, 38, 50, 60)) {
            val solution = Solver.solve(Rules.initial(Campaign.level(n)))
            assertEquals(Verdict.WINNABLE, solution.verdict, "niveau $n")
            assertTrue(solution.nodes < Solver.DEFAULT_BUDGET / 4, "niveau $n : ${solution.nodes} nœuds")
        }
    }

    private companion object {
        const val LATE = 58
    }
}
