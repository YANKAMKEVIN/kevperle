package dev.kevin.kevperle.domain.rules

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.LossReason
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveEvent
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.model.Status

/**
 * Règles des colliers.
 *  - On prend la perle du bout d'un fil et on la pose au bout d'un autre : sur une perle de la même
 *    sorte, ou sur un fil vide. Un fil plein ne reçoit plus rien.
 *  - Un fil qui porte toutes les perles d'une sorte, et rien d'autre, est un collier fini : son
 *    fermoir se referme et on n'y touche plus.
 *  - Un fil tenu par un fermoir ne donne ni ne reçoit rien tant que le collier de la sorte du fermoir
 *    n'est pas fini.
 *  - Gagné quand tous les colliers sont finis ; perdu quand plus aucune perle ne peut bouger.
 */
object Rules {
    fun initial(level: Level): GameState {
        val piles = level.strands.map { it.beads }
        val hidden = piles.map { if (level.hidden) (it.size - 1).coerceAtLeast(0) else 0 }
        return conclude(GameState(level, piles, hidden, Status.PLAYING))
    }

    /** Pourquoi on ne peut pas prendre la perle du bout de [from], ou `null` si on le peut. */
    fun giveRefusal(
        state: GameState,
        from: Int,
    ): Refusal? =
        when {
            state.piles[from].isEmpty() -> Refusal.EMPTY
            state.isClosed(from) -> Refusal.CLOSED
            state.isLocked(from) -> Refusal.LOCKED
            else -> null
        }

    /** Pourquoi le fil [to] ne peut pas recevoir la perle [kind], ou `null` s'il le peut. */
    fun takeRefusal(
        state: GameState,
        to: Int,
        kind: Kind,
    ): Refusal? {
        val top = state.top(to)
        return when {
            state.isClosed(to) -> Refusal.CLOSED
            state.isLocked(to) -> Refusal.LOCKED
            state.isFull(to) -> Refusal.FULL
            top != null && top != kind -> Refusal.MISMATCH
            else -> null
        }
    }

    fun canMove(
        state: GameState,
        move: Move,
    ): Boolean {
        if (move.from == move.to || move.from !in state.piles.indices || move.to !in state.piles.indices) return false
        val kind = state.top(move.from) ?: return false
        return giveRefusal(state, move.from) == null && takeRefusal(state, move.to, kind) == null
    }

    /** Fils qui peuvent recevoir la perle du bout de [from] (aperçu avant de poser). */
    fun targets(
        state: GameState,
        from: Int,
    ): List<Int> = state.piles.indices.filter { canMove(state, Move(from, it)) }

    /** Tous les coups permis. */
    fun legalMoves(state: GameState): List<Move> =
        state.piles.indices.flatMap { from ->
            if (giveRefusal(state, from) != null) emptyList() else targets(state, from).map { Move(from, it) }
        }

    fun move(
        state: GameState,
        move: Move,
    ): MoveResult {
        val (from, to) = move
        val n = state.piles.size
        if (state.status != Status.PLAYING || from !in 0 until n || to !in 0 until n || from == to) return MoveResult.Ignored
        giveRefusal(state, from)?.let { return MoveResult.Refused(move, it, from) }
        val kind = state.piles[from].last()
        takeRefusal(state, to, kind)?.let { return MoveResult.Refused(move, it, to) }

        val piles = state.piles.toMutableList()
        val fromIndex = piles[from].lastIndex
        piles[from] = piles[from].dropLast(1)
        piles[to] = piles[to] + kind
        val events = ArrayList<MoveEvent>()
        events += MoveEvent.Slid(from, to, kind, fromIndex, piles[to].lastIndex)

        val hidden = state.hidden.toMutableList()
        val left = piles[from]
        if (left.isNotEmpty() && hidden[from] > left.lastIndex) {
            hidden[from] = left.lastIndex
            events += MoveEvent.Revealed(from, left.lastIndex, left.last())
        }
        val next = GameState(state.level, piles, hidden, Status.PLAYING)
        // Le collier se finit sur le fil d'arrivée, ou sur celui de départ quand la perle ôtée était la seule intruse.
        for (strand in listOf(to, from)) {
            val closed = next.top(strand)?.takeIf { next.isClosed(strand) && it !in state.closedKinds } ?: continue
            events += MoveEvent.Closed(strand, closed)
            state.level.strands.forEachIndexed { i, s -> if (s.lock == closed) events += MoveEvent.Unlocked(i, closed) }
        }
        return MoveResult.Moved(conclude(next), events)
    }

    private fun conclude(state: GameState): GameState =
        when {
            state.necklacesDone == state.necklaces -> state.copy(status = Status.WON)
            legalMoves(state).isEmpty() -> state.copy(status = Status.LOST, loss = LossReason.STUCK)
            else -> state
        }

    /** Un niveau est cohérent si chaque fil tient ses perles et si chaque collier peut se finir. */
    fun validate(level: Level): String? {
        val maxCapacity = level.strands.maxOfOrNull { it.capacity } ?: 0
        return when {
            level.strands.isEmpty() || level.size > Level.MAX_STRANDS -> "Nombre de fils invalide"
            level.strands.any { it.capacity !in 1..Level.MAX_CAPACITY } -> "Longueur de fil invalide"
            level.strands.any { it.beads.size > it.capacity } -> "Un fil déborde"
            level.kinds.any { level.count(it) > maxCapacity } -> "Un collier ne tient sur aucun fil"
            level.strands.any { s -> s.lock != null && (level.count(s.lock) == 0 || s.lock in s.beads) } -> "Fermoir impossible à ouvrir"
            else -> null
        }
    }
}
