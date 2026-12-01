package dev.kevin.kevperle.domain.session

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict

/** Partie en cours, telle qu'on la sauvegarde : les coups joués et l'aide utilisée. */
data class SavedRun(
    val moves: List<Move> = emptyList(),
    val undos: Int = 0,
    val hints: Int = 0,
)

/**
 * Une partie sur un niveau : état courant, historique pour annuler (gratuit et illimité, même après
 * un échec), indices et décompte de l'aide utilisée pour les étoiles.
 */
class GameSession(
    val level: Level,
    saved: SavedRun = SavedRun(),
) {
    private val history = ArrayList<GameState>()
    private val played = ArrayList<Move>()

    var state: GameState = Rules.initial(level)
        private set

    var undos: Int = saved.undos
        private set

    var hints: Int = saved.hints
        private set

    val moves: List<Move> get() = played.toList()

    val canUndo: Boolean get() = history.isNotEmpty() && state.status != Status.WON

    init {
        // Une sauvegarde abîmée s'arrête au premier coup impossible : la partie reste jouable.
        for (move in saved.moves) {
            if (play(move) !is MoveResult.Moved) break
        }
    }

    fun play(move: Move): MoveResult {
        val result = Rules.move(state, move)
        if (result is MoveResult.Moved) {
            history += state
            played += move
            state = result.state
        }
        return result
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        state = history.removeAt(history.lastIndex)
        played.removeAt(played.lastIndex)
        undos++
        return true
    }

    fun restart() {
        history.clear()
        played.clear()
        state = Rules.initial(level)
        undos = 0
        hints = 0
    }

    fun snapshot(): SavedRun = SavedRun(moves, undos, hints)

    /** Vrai si la position actuelle ne peut plus être gagnée (`null` si la recherche n'a pas conclu). */
    fun isDeadEnd(budget: Int = Solver.DEFAULT_BUDGET): Boolean? =
        when (Solver.solve(state, budget).verdict) {
            Verdict.DEAD -> true
            Verdict.WINNABLE -> false
            Verdict.UNKNOWN -> null
        }

    /** Compte un indice demandé (il coûte une étoile). */
    fun useHint() {
        hints++
    }

    /** Demande un indice sur la position actuelle. */
    fun hint(budget: Int = Solver.DEFAULT_BUDGET): Hint {
        if (state.status != Status.PLAYING) return Hint.None
        useHint()
        return Hints.hintFor(state, budget)
    }

    /** Étoiles d'une victoire : 3 sans aucune aide, 2 sans indice, 1 sinon. */
    fun stars(): Int =
        when {
            hints == 0 && undos == 0 -> 3
            hints == 0 -> 2
            else -> 1
        }
}
