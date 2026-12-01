package dev.kevin.kevperle.scene

import dev.kevin.kevperle.A
import dev.kevin.kevperle.B
import dev.kevin.kevperle.HIDDEN
import dev.kevin.kevperle.LOCKED
import dev.kevin.kevperle.MIXED
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.play
import dev.kevin.kevperle.strand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoardSceneTest {
    private val timing = Timing()

    @Test
    fun `la perle prise se leve puis se repose`() {
        val scene = BoardScene(MIXED, timing)
        scene.reset(Rules.initial(MIXED))
        assertFalse(scene.animating(0))
        scene.select(0, 1_000)
        assertEquals(0, scene.selection)
        assertEquals(0f, scene.lift(0, 1_000))
        assertEquals(1f, scene.lift(0, 1_000 + timing.liftMs))
        assertEquals(0f, scene.lift(1, 1_050))
        assertTrue(scene.animating(1_050))
        scene.deselect(2_000)
        assertEquals(-1, scene.selection)
        assertEquals(1f, scene.lift(0, 2_000))
        assertEquals(0f, scene.lift(0, 2_000 + timing.liftMs))
        // Reposer sans rien de levé ne fait rien.
        scene.deselect(3_000)
        assertFalse(scene.animating(3_000))
    }

    @Test
    fun `la perle vole d'un fil a l'autre et sonne en se posant`() {
        val start = Rules.initial(MIXED)
        val scene = BoardScene(MIXED, timing)
        scene.reset(start)
        scene.select(0, 0)
        val moved = Rules.move(start, Move(0, 2)) as MoveResult.Moved
        val cues = scene.apply(moved.events, 500)
        assertEquals(listOf(Cue(500 + timing.flyMs, CueKind.LAND, 0)), cues)
        val flight = scene.flying(600).single()
        assertTrue(flight.flight.lifted)
        assertEquals(Flight(0, 2, true, 2, 0, A, 500), flight.flight)
        assertTrue(flight.progress > 0f && flight.progress < 1f)
        assertTrue(scene.landing(2, 0, 600))
        assertFalse(scene.landing(2, 0, 500 + timing.flyMs))
        assertTrue(scene.flying(500 + timing.flyMs).isEmpty())
        assertEquals(-1, scene.selection)
        assertEquals(500 + timing.flyMs, scene.settleAt)
    }

    @Test
    fun `une perle reprise en plein vol repart de sa place d'arrivee`() {
        val level = Level(listOf(strand(3, A, B, B), strand(3), strand(3)))
        val start = Rules.initial(level)
        val scene = BoardScene(level, timing)
        scene.reset(start)
        val first = Rules.move(start, Move(0, 1)) as MoveResult.Moved
        scene.apply(first.events, 0)
        val second = Rules.move(first.state, Move(1, 2)) as MoveResult.Moved
        scene.apply(second.events, 50)
        val flights = scene.flying(60)
        assertEquals(1, flights.size)
        assertEquals(1, flights[0].flight.from)
        assertFalse(flights[0].flight.lifted)
    }

    @Test
    fun `le collier fini se ferme et le fermoir qu'il tenait s'ouvre ensuite`() {
        val parked = Rules.initial(LOCKED).play(1 to 3)
        val scene = BoardScene(LOCKED, timing)
        scene.reset(parked)
        assertEquals(-1f, scene.closing(1, 0))
        assertEquals(-1f, scene.unlocking(0, 0))
        val moved = Rules.move(parked, Move(2, 1)) as MoveResult.Moved
        val cues = scene.apply(moved.events, 1_000)
        val land = 1_000 + timing.flyMs
        val open = land + timing.closeMs / 2
        assertEquals(listOf(Cue(land, CueKind.LAND, 2), Cue(land, CueKind.CLOSE), Cue(open, CueKind.UNLOCK)), cues)
        assertEquals(-1f, scene.closing(1, land - 1))
        assertEquals(0f, scene.closing(1, land))
        assertEquals(1f, scene.closing(1, land + timing.closeMs))
        assertEquals(1f, scene.unlocking(0, open + timing.unlockMs))
        assertEquals(open + timing.unlockMs, scene.settleAt)
    }

    @Test
    fun `la perle decouverte se retourne`() {
        val start = Rules.initial(HIDDEN)
        val scene = BoardScene(HIDDEN, timing)
        scene.reset(start)
        val moved = Rules.move(start, Move(0, 2)) as MoveResult.Moved
        scene.apply(moved.events, 0)
        assertEquals(0.5f, scene.revealing(0, timing.revealMs / 2), 0.01f)
        assertEquals(-1f, scene.revealing(0, timing.revealMs))
        assertEquals(-1f, scene.revealing(1, 10))
    }

    @Test
    fun `un fil qui refuse sursaute`() {
        val scene = BoardScene(MIXED, timing)
        scene.reset(Rules.initial(MIXED))
        assertEquals(-1f, scene.bumping(2, 0))
        scene.bump(2, 100)
        assertEquals(0.5f, scene.bumping(2, 100 + timing.bumpMs / 2), 0.01f)
        assertEquals(-1f, scene.bumping(2, 100 + timing.bumpMs))
        assertTrue(scene.animating(100))
    }

    @Test
    fun `reprendre une partie montre les colliers finis et les fermoirs ouverts sans animation`() {
        val opened = Rules.initial(LOCKED).play(1 to 3, 2 to 1)
        val scene = BoardScene(LOCKED, timing)
        scene.select(0, 0)
        scene.reset(opened)
        assertEquals(1f, scene.closing(1, 0))
        assertEquals(1f, scene.unlocking(0, 0))
        assertEquals(-1f, scene.closing(0, 0))
        assertEquals(-1, scene.selection)
        assertFalse(scene.animating(0))
    }

    @Test
    fun `en mode rapide tout est deja fini`() {
        val start = Rules.initial(MIXED)
        val scene = BoardScene(MIXED, Timing.INSTANT)
        scene.reset(start)
        scene.select(0, 10)
        assertEquals(1f, scene.lift(0, 10))
        val moved = Rules.move(start, Move(0, 2)) as MoveResult.Moved
        scene.apply(moved.events, 10)
        assertTrue(scene.flying(10).isEmpty())
        assertFalse(scene.animating(10))
    }
}
