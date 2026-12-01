package dev.kevin.kevperle.domain

import dev.kevin.kevperle.A
import dev.kevin.kevperle.B
import dev.kevin.kevperle.C
import dev.kevin.kevperle.HIDDEN
import dev.kevin.kevperle.LOCKED
import dev.kevin.kevperle.MIXED
import dev.kevin.kevperle.TRAP
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.LossReason
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveEvent
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.model.Shape
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.play
import dev.kevin.kevperle.strand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {
    @Test
    fun `chaque sorte a sa propre forme`() {
        assertEquals(
            Kind.entries.size,
            Kind.entries
                .map { it.shape }
                .distinct()
                .size,
        )
        assertEquals(Shape.entries.size, Kind.entries.size)
    }

    @Test
    fun `une perle se pose sur sa sorte ou sur un fil vide`() {
        val s = Rules.initial(MIXED)
        assertEquals(listOf(2), Rules.targets(s, 0))
        val moved = assertIs<MoveResult.Moved>(Rules.move(s, Move(0, 2)))
        assertEquals(listOf(listOf(A, B), listOf(B, A, B), listOf(A)), moved.state.piles)
        assertEquals(listOf<MoveEvent>(MoveEvent.Slid(0, 2, A, 2, 0)), moved.events)
        // Indigo sur indigo : permis.
        assertTrue(Rules.canMove(moved.state, Move(1, 0)))
        // Indigo sur corail : refusé, et c'est le fil d'arrivée qui est en cause.
        assertEquals(MoveResult.Refused(Move(1, 2), Refusal.MISMATCH, 2), Rules.move(moved.state, Move(1, 2)))
    }

    @Test
    fun `un fil plein ou vide se refuse avec sa raison`() {
        val s = Rules.initial(MIXED).play(0 to 2)
        val full = s.play(1 to 0)
        assertEquals(MoveResult.Refused(Move(2, 0), Refusal.FULL, 0), Rules.move(full, Move(2, 0)))
        val empty = Rules.initial(MIXED)
        assertEquals(MoveResult.Refused(Move(2, 0), Refusal.EMPTY, 2), Rules.move(empty, Move(2, 0)))
        assertEquals(Refusal.EMPTY, Rules.giveRefusal(empty, 2))
        assertNull(Rules.giveRefusal(empty, 0))
    }

    @Test
    fun `les coups sans objet sont ignores`() {
        val s = Rules.initial(MIXED)
        assertEquals(MoveResult.Ignored, Rules.move(s, Move(0, 0)))
        assertEquals(MoveResult.Ignored, Rules.move(s, Move(0, 9)))
        assertEquals(MoveResult.Ignored, Rules.move(s, Move(-1, 0)))
        assertFalse(Rules.canMove(s, Move(1, 1)))
        assertFalse(Rules.canMove(s, Move(7, 1)))
        assertFalse(Rules.canMove(s, Move(2, 1)))
    }

    @Test
    fun `un collier fini se ferme et on n'y touche plus`() {
        val s = Rules.initial(MIXED).play(0 to 2, 1 to 0, 1 to 2)
        val result = assertIs<MoveResult.Moved>(Rules.move(s, Move(0, 1)))
        assertEquals(MoveEvent.Slid(0, 1, B, 2, 1), result.events.first())
        val more = result.state.play(0 to 1)
        assertTrue(more.isClosed(1))
        assertEquals(setOf(B), more.closedKinds)
        assertEquals(Refusal.CLOSED, Rules.giveRefusal(more, 1))
        assertEquals(Refusal.CLOSED, Rules.takeRefusal(more, 1, B))
        val won = assertIs<MoveResult.Moved>(Rules.move(more, Move(0, 2)))
        assertTrue(won.events.contains(MoveEvent.Closed(2, A)))
        assertEquals(Status.WON, won.state.status)
        assertEquals(2, won.state.necklacesDone)
        assertEquals(MoveResult.Ignored, Rules.move(won.state, Move(2, 0)))
    }

    @Test
    fun `un fermoir tient son fil jusqu'au collier de sa sorte`() {
        val s = Rules.initial(LOCKED)
        assertTrue(s.isLocked(0))
        assertEquals(Refusal.LOCKED, Rules.giveRefusal(s, 0))
        assertEquals(MoveResult.Refused(Move(1, 0), Refusal.LOCKED, 0), Rules.move(s, Move(1, 0)))
        val parked = s.play(1 to 3)
        val opened = assertIs<MoveResult.Moved>(Rules.move(parked, Move(2, 1)))
        assertEquals(
            listOf(MoveEvent.Slid(2, 1, A, 0, 2), MoveEvent.Closed(1, A), MoveEvent.Unlocked(0, A)),
            opened.events,
        )
        assertFalse(opened.state.isLocked(0))
        assertEquals(Status.WON, opened.state.play(3 to 0).status)
    }

    @Test
    fun `les perles cachees se decouvrent en arrivant au bout`() {
        val s = Rules.initial(HIDDEN)
        assertEquals(listOf(2, 2, 0), s.hidden)
        assertTrue(s.isHidden(0, 1))
        assertFalse(s.isHidden(0, 2))
        val moved = assertIs<MoveResult.Moved>(Rules.move(s, Move(0, 2)))
        assertEquals(MoveEvent.Revealed(0, 1, B), moved.events.last())
        assertEquals(listOf(1, 2, 0), moved.state.hidden)
        // Une perle posée par-dessus ne recache rien.
        val back = moved.state.play(1 to 0)
        assertEquals(listOf(1, 1, 0), back.hidden)
    }

    @Test
    fun `plus aucun coup possible - c'est perdu`() {
        val s = Rules.initial(TRAP).play(0 to 2)
        assertEquals(Status.LOST, s.status)
        assertEquals(LossReason.STUCK, s.loss)
        assertTrue(Rules.legalMoves(s).isEmpty())
        val blocked = Rules.initial(Level(listOf(strand(2, A, B), strand(2, B, A))))
        assertEquals(Status.LOST, blocked.status)
    }

    @Test
    fun `la bonne voie gagne le piege`() {
        val s = Rules.initial(TRAP)
        assertEquals(listOf(Move(0, 2), Move(1, 2)), Rules.legalMoves(s))
        assertEquals(Status.WON, s.play(1 to 2, 1 to 2, 0 to 1).status)
        assertEquals(listOf(A, B, C), TRAP.kinds)
        assertEquals(6, TRAP.beadCount)
        assertTrue(TRAP.hasLengths)
        assertFalse(TRAP.hasLocks)
        assertTrue(LOCKED.hasLocks)
    }

    @Test
    fun `un niveau sans perles est deja gagne`() {
        assertEquals(Status.WON, Rules.initial(Level(listOf(strand(3)))).status)
    }

    @Test
    fun `la validation refuse les niveaux impossibles`() {
        assertNull(Rules.validate(MIXED))
        assertNull(Rules.validate(LOCKED))
        assertEquals("Nombre de fils invalide", Rules.validate(Level(emptyList())))
        assertEquals("Longueur de fil invalide", Rules.validate(Level(listOf(strand(9)))))
        assertEquals("Un fil déborde", Rules.validate(Level(listOf(strand(1, A, A)))))
        assertEquals("Un collier ne tient sur aucun fil", Rules.validate(Level(listOf(strand(2, A, A), strand(2, A)))))
        assertEquals("Fermoir impossible à ouvrir", Rules.validate(Level(listOf(strand(3, A, lock = A), strand(3, A)))))
        assertEquals("Fermoir impossible à ouvrir", Rules.validate(Level(listOf(strand(3, A, lock = B)))))
    }

    @Test
    fun `deux niveaux identiques sont egaux`() {
        val copy = Level(MIXED.strands.toList())
        assertEquals(MIXED, copy)
        assertEquals(MIXED.hashCode(), copy.hashCode())
        assertFalse(MIXED == HIDDEN)
        assertFalse(MIXED.equals("fil"))
    }
}
