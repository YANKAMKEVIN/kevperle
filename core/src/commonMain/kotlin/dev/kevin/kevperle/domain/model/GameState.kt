package dev.kevin.kevperle.domain.model

enum class Status { PLAYING, WON, LOST }

/** Pourquoi la partie est perdue. */
enum class LossReason {
    /** Plus aucune perle ne peut bouger. */
    STUCK,

    /** Les perles bougent encore, mais le solveur a prouvé qu'on ne peut plus finir tous les colliers. */
    DEAD_END,
}

/**
 * État d'une partie : les perles de chaque fil ([piles], de bas en haut) et, pour chaque fil, le nombre
 * de perles encore cachées tout en bas ([hidden]). Un fil est « fermé » quand il porte toutes les
 * perles de sa sorte et rien d'autre : le collier est fini, son fermoir se referme.
 */
data class GameState(
    val level: Level,
    val piles: List<List<Kind>>,
    val hidden: List<Int>,
    val status: Status,
    val loss: LossReason? = null,
) {
    /** Sortes dont le collier est fini. */
    val closedKinds: Set<Kind> = piles.indices.mapNotNullTo(LinkedHashSet()) { i -> piles[i].firstOrNull()?.takeIf { isClosed(i) } }

    fun top(strand: Int): Kind? = piles[strand].lastOrNull()

    fun isFull(strand: Int): Boolean = piles[strand].size >= level.strands[strand].capacity

    fun isClosed(strand: Int): Boolean {
        val pile = piles[strand]
        val kind = pile.firstOrNull() ?: return false
        return pile.size == level.count(kind) && pile.all { it == kind }
    }

    /** Le fil est encore tenu par son fermoir. */
    fun isLocked(strand: Int): Boolean = level.strands[strand].lock?.let { it !in closedKinds } ?: false

    /** La perle [index] du fil [strand] est encore cachée. */
    fun isHidden(
        strand: Int,
        index: Int,
    ): Boolean = index < hidden[strand]

    /** Colliers finis et à finir. */
    val necklacesDone: Int get() = closedKinds.size

    val necklaces: Int get() = level.kinds.size
}

/** Ce qui empêche un coup : l'écran le dit en clair. */
enum class Refusal {
    /** Le fil de départ est vide. */
    EMPTY,

    /** Le fil est tenu par un fermoir. */
    LOCKED,

    /** Le collier est fini : on n'y touche plus. */
    CLOSED,

    /** Le fil d'arrivée est plein. */
    FULL,

    /** La perle du bout d'arrivée est d'une autre sorte. */
    MISMATCH,
}

/** Ce qui s'est passé pendant un coup, dans l'ordre (l'écran l'anime tel quel). */
sealed interface MoveEvent {
    /** Une perle passe du bout de [from] (rang [fromIndex]) au bout de [to] (rang [toIndex]). */
    data class Slid(
        val from: Int,
        val to: Int,
        val kind: Kind,
        val fromIndex: Int,
        val toIndex: Int,
    ) : MoveEvent

    /** La perle [index] du fil [strand] se découvre. */
    data class Revealed(
        val strand: Int,
        val index: Int,
        val kind: Kind,
    ) : MoveEvent

    /** Le collier [kind] est fini sur le fil [strand]. */
    data class Closed(
        val strand: Int,
        val kind: Kind,
    ) : MoveEvent

    /** Le fermoir du fil [strand] s'ouvre (le collier [kind] est fini). */
    data class Unlocked(
        val strand: Int,
        val kind: Kind,
    ) : MoveEvent
}

/** Résultat d'un coup. */
sealed interface MoveResult {
    data class Moved(
        val state: GameState,
        val events: List<MoveEvent>,
    ) : MoveResult

    /** Le coup est interdit : on dit pourquoi, et quel fil en est la cause. */
    data class Refused(
        val move: Move,
        val reason: Refusal,
        /** Fil en cause : celui de départ (vide, fermé, tenu) ou celui d'arrivée. */
        val strand: Int,
    ) : MoveResult

    /** Coup sans objet (partie finie, fil inconnu, même fil). */
    data object Ignored : MoveResult
}
