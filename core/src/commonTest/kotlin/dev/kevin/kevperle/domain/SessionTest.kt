package dev.kevin.kevperle.domain

import dev.kevin.kevperle.A
import dev.kevin.kevperle.B
import dev.kevin.kevperle.C
import dev.kevin.kevperle.DEAD_TRAP
import dev.kevin.kevperle.HIDDEN
import dev.kevin.kevperle.LOCKED
import dev.kevin.kevperle.MIXED
import dev.kevin.kevperle.TRAP
import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.session.GameSession
import dev.kevin.kevperle.domain.session.Hint
import dev.kevin.kevperle.domain.session.HintReason
import dev.kevin.kevperle.domain.session.Hints
import dev.kevin.kevperle.domain.session.SavedRun
import dev.kevin.kevperle.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {
    @Test
    fun `annuler est gratuit - illimite et possible apres un echec`() {
        val s = GameSession(TRAP)
        assertFalse(s.canUndo)
        assertFalse(s.undo())
        s.play(Move(0, 2))
        assertEquals(Status.LOST, s.state.status)
        assertTrue(s.canUndo)
        assertTrue(s.undo())
        assertEquals(Rules.initial(TRAP), s.state)
        assertEquals(1, s.undos)
        assertEquals(SavedRun(emptyList(), undos = 1), s.snapshot())
    }

    @Test
    fun `un coup refuse ne change rien`() {
        val s = GameSession(MIXED)
        assertIs<MoveResult.Refused>(s.play(Move(2, 0)))
        assertEquals(emptyList(), s.moves)
        assertFalse(s.canUndo)
    }

    @Test
    fun `la partie reprend coup par coup et s'arrete au premier coup abime`() {
        val s = GameSession(MIXED, SavedRun(listOf(Move(0, 2), Move(1, 0), Move(2, 2), Move(1, 2)), undos = 2, hints = 1))
        assertEquals(listOf(Move(0, 2), Move(1, 0)), s.moves)
        assertEquals(2, s.undos)
        assertEquals(1, s.hints)
    }

    @Test
    fun `recommencer efface tout`() {
        val s = GameSession(MIXED, SavedRun(listOf(Move(0, 2)), undos = 1, hints = 1))
        s.restart()
        assertEquals(Rules.initial(MIXED), s.state)
        assertEquals(SavedRun(), s.snapshot())
    }

    @Test
    fun `les etoiles comptent l'aide`() {
        val clean = GameSession(TRAP)
        listOf(Move(1, 2), Move(1, 2), Move(0, 1)).forEach { clean.play(it) }
        assertEquals(Status.WON, clean.state.status)
        assertFalse(clean.canUndo)
        assertEquals(3, clean.stars())
        assertEquals(2, GameSession(TRAP, SavedRun(undos = 1)).stars())
        val helped = GameSession(TRAP)
        assertIs<Hint.Play>(helped.hint())
        assertEquals(1, helped.stars())
        assertEquals(Hint.None, clean.hint())
    }

    @Test
    fun `l'impasse se detecte`() {
        val s = GameSession(DEAD_TRAP)
        assertEquals(false, s.isDeadEnd())
        s.play(Move(0, 2))
        assertEquals(true, s.isDeadEnd())
        assertEquals(Hint.Undo, Hints.hintFor(s.state))
        assertNull(GameSession(Campaign.level(LATE)).isDeadEnd(budget = 1))
        assertEquals(Hint.None, Hints.hintFor(Rules.initial(Campaign.level(LATE)), budget = 1))
    }

    @Test
    fun `l'indice dit pourquoi`() {
        // Le piège : le bon coup met le safran à l'écart, sur le fil vide.
        assertEquals(Hint.Play(Move(1, 2), HintReason.PARK, C, C), Hints.hintFor(Rules.initial(TRAP)))
        val parked = Rules.initial(TRAP).play(1 to 2)
        assertEquals(Hint.Play(Move(1, 2), HintReason.CLOSE, C, B), Hints.explain(parked, Move(1, 2)))
        val stack = Rules.initial(MIXED).play(0 to 2)
        assertEquals(Hint.Play(Move(1, 0), HintReason.STACK, B, A), Hints.explain(stack, Move(1, 0)))
        val lock = Rules.initial(LOCKED).play(1 to 3)
        assertEquals(Hint.Play(Move(2, 1), HintReason.UNLOCK, A, null), Hints.explain(lock, Move(2, 1)))
        assertEquals(Hint.None, Hints.explain(Rules.initial(MIXED), Move(2, 0)))
    }

    @Test
    fun `l'indice ne devoile pas une perle cachee`() {
        val hint = assertIs<Hint.Play>(Hints.explain(Rules.initial(HIDDEN), Move(0, 2)))
        assertNull(hint.under)
        assertEquals(A, hint.kind)
        val shown = assertIs<Hint.Play>(Hints.explain(Rules.initial(MIXED), Move(0, 2)))
        assertEquals(B, shown.under)
    }

    private companion object {
        const val LATE = 58
    }
}
