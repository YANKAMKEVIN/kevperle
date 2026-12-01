package dev.kevin.kevperle.domain.solver

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.Status

enum class Verdict { WINNABLE, DEAD, UNKNOWN }

/** Résultat d'une recherche : verdict, et la suite de coups gagnante si la partie est gagnable. */
data class Solution(
    val verdict: Verdict,
    val moves: List<Move> = emptyList(),
    val nodes: Int = 0,
)

/**
 * Solveur : recherche « meilleur d'abord » (A* pondéré) sur une représentation compacte des fils.
 * Chaque position atteignable n'est visitée qu'une fois : si la file s'épuise sans victoire, la
 * position est une impasse certaine. Sert à vérifier les niveaux, à signaler une impasse dès qu'elle
 * se crée et à donner un indice qui s'explique.
 */
object Solver {
    const val DEFAULT_BUDGET = 40_000

    fun solve(
        state: GameState,
        budget: Int = DEFAULT_BUDGET,
    ): Solution {
        if (state.status == Status.WON) return Solution(Verdict.WINNABLE)
        if (state.status == Status.LOST) return Solution(Verdict.DEAD)
        val board = Board.of(state)
        val start = Node(board.encode(state), null, null, 0)
        val seen = HashSet<String>()
        seen += board.key(start.piles)
        val open = NodeHeap()
        open.push(start, board.heuristic(start.piles))
        var nodes = 0
        while (open.isNotEmpty()) {
            val node = open.pop()
            if (++nodes > budget) return Solution(Verdict.UNKNOWN, nodes = nodes)
            for (move in board.moves(node.piles)) {
                val piles = board.play(node.piles, move)
                if (!seen.add(board.key(piles))) continue
                val child = Node(piles, node, move, node.depth + 1)
                if (board.won(piles)) return Solution(Verdict.WINNABLE, child.path(), nodes)
                open.push(child, child.depth + WEIGHT * board.heuristic(piles))
            }
        }
        return Solution(Verdict.DEAD, nodes = nodes)
    }

    /** Poids de l'estimation : plus il est fort, plus la recherche fonce (solutions un peu plus longues). */
    private const val WEIGHT = 2
}

/** Une position explorée, reliée à celle d'où elle vient. */
internal class Node(
    val piles: Array<String>,
    val parent: Node?,
    val move: Move?,
    val depth: Int,
) {
    fun path(): List<Move> {
        val list = ArrayList<Move>()
        var n: Node? = this
        while (n?.move != null) {
            list += n.move!!
            n = n.parent
        }
        return list.asReversed()
    }
}

/** File de priorité (tas binaire) : la plus petite priorité d'abord, puis la plus ancienne. */
internal class NodeHeap {
    private val nodes = ArrayList<Node>()
    private val keys = ArrayList<Long>()
    private var order = 0L

    fun isNotEmpty(): Boolean = nodes.isNotEmpty()

    fun push(
        node: Node,
        priority: Int,
    ) {
        nodes += node
        keys += (priority.toLong() shl ORDER_BITS) or (order++ and ORDER_MASK)
        var i = nodes.lastIndex
        while (i > 0) {
            val parent = (i - 1) / 2
            if (keys[parent] <= keys[i]) break
            swap(i, parent)
            i = parent
        }
    }

    fun pop(): Node {
        val top = nodes[0]
        val last = nodes.lastIndex
        swap(0, last)
        nodes.removeAt(last)
        keys.removeAt(last)
        var i = 0
        while (true) {
            val l = 2 * i + 1
            val r = l + 1
            var m = i
            if (l < nodes.size && keys[l] < keys[m]) m = l
            if (r < nodes.size && keys[r] < keys[m]) m = r
            if (m == i) break
            swap(i, m)
            i = m
        }
        return top
    }

    private fun swap(
        a: Int,
        b: Int,
    ) {
        val n = nodes[a]
        nodes[a] = nodes[b]
        nodes[b] = n
        val k = keys[a]
        keys[a] = keys[b]
        keys[b] = k
    }

    private companion object {
        const val ORDER_BITS = 32
        const val ORDER_MASK = 0xFFFFFFFFL
    }
}
