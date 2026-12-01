package dev.kevin.kevperle.domain.session

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveEvent
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict

/** Pourquoi l'indice propose ce coup. */
enum class HintReason {
    /** Ce coup finit le collier. */
    CLOSE,

    /** Ce coup ouvre un fermoir (le collier qui le tient se finit). */
    UNLOCK,

    /** La perle rejoint ses semblables. */
    STACK,

    /** La perle va à l'écart sur un fil vide : elle gênait celles du dessous. */
    PARK,
}

/** Un indice qui s'explique, sans jouer à la place du joueur : il montre le coup et dit pourquoi. */
sealed interface Hint {
    data class Play(
        val move: Move,
        val reason: HintReason,
        /** Sorte de la perle à déplacer. */
        val kind: Kind,
        /** Sorte découverte ou dégagée sous elle, s'il y en a une. */
        val under: Kind?,
    ) : Hint

    /** La partie n'est plus gagnable : il faut revenir en arrière. */
    data object Undo : Hint

    /** Recherche trop longue : pas d'indice sûr. */
    data object None : Hint
}

/** Calcul des indices : pur, utilisable hors du fil principal. */
object Hints {
    fun hintFor(
        state: GameState,
        budget: Int = Solver.DEFAULT_BUDGET,
    ): Hint {
        val solution = Solver.solve(state, budget)
        return when (solution.verdict) {
            Verdict.DEAD -> Hint.Undo
            Verdict.UNKNOWN -> Hint.None
            Verdict.WINNABLE -> solution.moves.firstOrNull()?.let { explain(state, it) } ?: Hint.None
        }
    }

    /** Dit pourquoi le coup [move] est bon, d'après ce qu'il change. */
    fun explain(
        state: GameState,
        move: Move,
    ): Hint {
        val moved = Rules.move(state, move) as? MoveResult.Moved ?: return Hint.None
        val kind = state.top(move.from) ?: return Hint.None
        val pile = state.piles[move.from]
        // Une perle encore cachée ne se nomme pas : l'indice ne triche pas.
        val under = pile.getOrNull(pile.lastIndex - 1)?.takeUnless { state.isHidden(move.from, pile.lastIndex - 1) }
        val reason =
            when {
                moved.events.any { it is MoveEvent.Unlocked } -> HintReason.UNLOCK
                moved.events.any { it is MoveEvent.Closed } -> HintReason.CLOSE
                state.top(move.to) == kind -> HintReason.STACK
                else -> HintReason.PARK
            }
        return Hint.Play(move, reason, kind, under)
    }
}
