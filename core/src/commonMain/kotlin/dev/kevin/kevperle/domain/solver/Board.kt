package dev.kevin.kevperle.domain.solver

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Move

/**
 * Représentation compacte des fils pour le solveur : une chaîne par fil, une lettre par perle (de bas
 * en haut). Les règles sont les mêmes que [dev.kevin.kevperle.domain.rules.Rules] (les tests le vérifient).
 */
internal class Board private constructor(
    private val caps: IntArray,
    /** Sorte du fermoir de chaque fil (rang de [Kind]), ou -1. */
    private val locks: IntArray,
    /** Nombre de perles de chaque sorte. */
    private val counts: IntArray,
    /** Fils interchangeables (même longueur, même fermoir) : la position les confond. */
    private val groups: List<IntArray>,
) {
    fun encode(
        state: GameState,
    ): Array<String> = Array(state.piles.size) { i -> CharArray(state.piles[i].size) { j -> letter(state.piles[i][j]) }.concatToString() }

    private fun closed(pile: String): Boolean {
        if (pile.isEmpty()) return false
        val c = pile[0]
        return pile.length == counts[c - BASE] && pile.all { it == c }
    }

    private fun closedMask(piles: Array<String>): Int {
        var mask = 0
        for (p in piles) if (closed(p)) mask = mask or (1 shl (p[0] - BASE))
        return mask
    }

    private fun locked(
        i: Int,
        mask: Int,
    ): Boolean = locks[i] >= 0 && mask and (1 shl locks[i]) == 0

    fun won(piles: Array<String>): Boolean = piles.all { it.isEmpty() || closed(it) }

    /** Coups permis ; un seul fil vide essayé par groupe de fils interchangeables. */
    fun moves(piles: Array<String>): List<Move> {
        val mask = closedMask(piles)
        val list = ArrayList<Move>()
        for (from in piles.indices) {
            val src = piles[from]
            if (src.isEmpty() || closed(src) || locked(from, mask)) continue
            var emptyGroups = 0L
            for (to in piles.indices) {
                if (!accepts(piles, to, from, src[src.length - 1], mask)) continue
                if (piles[to].isEmpty()) {
                    val bit = 1L shl groupOf[to]
                    if (emptyGroups and bit != 0L) continue
                    emptyGroups = emptyGroups or bit
                }
                list += Move(from, to)
            }
        }
        return list
    }

    /** Le fil [to] peut recevoir la perle [c] venue de [from]. */
    private fun accepts(
        piles: Array<String>,
        to: Int,
        from: Int,
        c: Char,
        mask: Int,
    ): Boolean {
        val dst = piles[to]
        return to != from &&
            !locked(to, mask) &&
            dst.length < caps[to] &&
            !closed(dst) &&
            (dst.isEmpty() || dst[dst.length - 1] == c)
    }

    fun play(
        piles: Array<String>,
        move: Move,
    ): Array<String> {
        val next = piles.copyOf()
        val src = piles[move.from]
        next[move.from] = src.substring(0, src.length - 1)
        next[move.to] = piles[move.to] + src[src.length - 1]
        return next
    }

    /** Clé de la position : les fils interchangeables sont triés, l'ordre entre eux ne compte pas. */
    fun key(piles: Array<String>): String {
        val sb = StringBuilder()
        for (group in groups) {
            if (group.size == 1) {
                sb.append(piles[group[0]]).append('|')
            } else {
                group.map { piles[it] }.sorted().forEach { sb.append(it).append('|') }
            }
            sb.append('#')
        }
        return sb.toString()
    }

    /**
     * Estimation du nombre de coups restants : chaque perle posée sur une autre sorte devra bouger,
     * et pour chaque sorte, seule une base (sur un fil assez long) peut rester en place.
     */
    fun heuristic(piles: Array<String>): Int {
        var h = 0
        val total = IntArray(counts.size)
        val keep = IntArray(counts.size)
        for (i in piles.indices) {
            val p = piles[i]
            if (p.isEmpty()) continue
            val k = p[0] - BASE
            var run = 1
            while (run < p.length && p[run] == p[0]) run++
            h += p.length - run
            total[k] += run
            if (caps[i] >= counts[k] && run > keep[k]) keep[k] = run
        }
        for (k in counts.indices) h += total[k] - keep[k]
        return h
    }

    private val groupOf = IntArray(caps.size).also { g -> groups.forEachIndexed { gi, members -> members.forEach { g[it] = gi } } }

    companion object {
        private const val BASE = 'a'

        private fun letter(kind: Kind): Char = BASE + kind.ordinal

        fun of(state: GameState): Board {
            val strands = state.level.strands
            val caps = IntArray(strands.size) { strands[it].capacity }
            val locks = IntArray(strands.size) { strands[it].lock?.ordinal ?: -1 }
            val groups =
                strands.indices
                    .groupBy { caps[it] * GROUP_STRIDE + locks[it] }
                    .values
                    .map { it.toIntArray() }
            return Board(caps, locks, state.level.counts.copyOf(), groups)
        }

        private const val GROUP_STRIDE = 16
    }
}
