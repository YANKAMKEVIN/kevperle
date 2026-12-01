package dev.kevin.kevperle.domain

import dev.kevin.kevperle.domain.generator.GenParams
import dev.kevin.kevperle.domain.generator.LevelGenerator
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kit.random.Mulberry32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeneratorTest {
    private val params = GenParams(kinds = 4, lengths = true, hidden = true, locks = 1, minMoves = 12)

    @Test
    fun `meme graine meme niveau`() {
        assertEquals(LevelGenerator.generate(params, 42), LevelGenerator.generate(params, 42))
        assertNotEquals(LevelGenerator.generate(params, 42), LevelGenerator.generate(params, 43))
    }

    @Test
    fun `les niveaux generes sont coherents et gagnables`() {
        for (seed in 1L..40L) {
            val level = LevelGenerator.generate(params, seed)
            assertNull(Rules.validate(level), "graine $seed")
            assertEquals(params.kinds, level.kinds.size)
            assertEquals(params.kinds + params.spare, level.size)
            assertTrue(level.hidden)
            assertEquals(1, level.strands.count { it.lock != null })
            assertTrue(level.strands.all { s -> s.lock == null || s.lock !in s.beads })
            assertEquals(0, Rules.initial(level).necklacesDone)
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "graine $seed")
        }
    }

    @Test
    fun `sans longueurs - tous les fils se ressemblent`() {
        val level = LevelGenerator.generate(GenParams(kinds = 3, perKind = 4), 7)
        assertTrue(level.strands.all { it.capacity == 4 })
        assertTrue(level.kinds.all { level.count(it) == 4 })
        assertTrue(level.strands.takeLast(2).all { it.beads.isEmpty() })
    }

    @Test
    fun `les longueurs varient de trois a six`() {
        val caps =
            (1L..30L).flatMap { seed ->
                LevelGenerator
                    .generate(params, seed)
                    .strands
                    .dropLast(2)
                    .map { it.capacity }
            }
        assertEquals(setOf(3, 4, 5, 6), caps.toSet())
    }

    @Test
    fun `un tirage trop simple ou injouable est ecarte`() {
        // Une seule sorte : son collier est fini avant de commencer.
        assertNull(LevelGenerator.deal(GenParams(kinds = 1, spare = 1), Mulberry32(1)))
        // Trop de fermoirs pour les sortes disponibles : on en pose ce qu'on peut.
        val level = LevelGenerator.generate(GenParams(kinds = 2, locks = 5), 3)
        assertTrue(level.strands.count { it.lock != null } <= 2)
    }

    @Test
    fun `une exigence trop forte garde le plus long tirage trouve`() {
        val level = LevelGenerator.generate(GenParams(kinds = 3, minMoves = 500), 5)
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict)
    }

    @Test
    fun `les parametres impossibles sont refuses`() {
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(kinds = 0), 1) }
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(kinds = Kind.entries.size + 1), 1) }
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(kinds = 7, spare = 6), 1) }
        assertFailsWith<IllegalStateException> { LevelGenerator.generate(GenParams(kinds = 1, spare = 1), 1) }
    }
}
