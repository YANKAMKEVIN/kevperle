package dev.kevin.kevperle

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Progress
import dev.kevin.kevperle.domain.model.Strand
import dev.kevin.kevperle.domain.repository.ProgressRepository
import dev.kevin.kevperle.domain.rules.Rules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Progression en mémoire pour les tests ; [fail] simule un stockage plein. */
class FakeProgressRepository(
    start: Progress = Progress(),
    var fail: Boolean = false,
) : ProgressRepository {
    private val state = MutableStateFlow(start)
    override val progress: StateFlow<Progress> = state

    override fun update(transform: (Progress) -> Progress): Boolean {
        state.value = transform(state.value).let { it.copy(writes = it.writes + 1) }
        return !fail
    }

    override fun reset() {
        state.value = Progress()
    }
}

val A = Kind.CORAIL
val B = Kind.INDIGO
val C = Kind.SAFRAN

fun strand(
    capacity: Int,
    vararg beads: Kind,
    lock: Kind? = null,
) = Strand(capacity, beads.toList(), lock)

/** Deux sortes mêlées et un fil vide : il faut creuser. */
val MIXED = Level(listOf(strand(3, A, B, A), strand(3, B, A, B), strand(3)))

/** Un fil tenu par le fermoir corail : il s'ouvre quand le collier corail est fini. */
val LOCKED =
    Level(listOf(strand(3, B, B, lock = A), strand(3, A, A, B), strand(3, A), strand(3)))

/** Le piège : 0 → 2 finit le corail trop tôt et bloque tout ; 1 → 2 gagne. */
val TRAP = Level(listOf(strand(3, A, A, B), strand(3, B, C, C), strand(2)))

/** L'impasse : 0 → 2 laisse des coups possibles, mais plus aucune victoire ; 1 → 2 reste gagnable. */
val DEAD_TRAP = Level(listOf(strand(4, A, A, B, A), strand(4, B, A, B, B), strand(3)))

/** Perles cachées sous celles du bout. */
val HIDDEN = Level(listOf(strand(3, A, B, A), strand(3, B, A, B), strand(3)), hidden = true)

fun GameState.play(vararg moves: Pair<Int, Int>): GameState =
    moves.fold(this) { s, (from, to) -> (Rules.move(s, Move(from, to)) as MoveResult.Moved).state }
