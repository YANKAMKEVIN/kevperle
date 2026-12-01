package dev.kevin.kevperle.domain.model

/** Forme d'une perle : elle double la couleur, la règle ne repose jamais sur la couleur seule. */
enum class Shape { ROND, LOSANGE, CARRE, TRIANGLE, GOUTTE, HEXAGONE, FLEUR }

/** Les sortes de perles. Chacune a sa couleur (dans la palette) ET sa forme. */
enum class Kind(
    val shape: Shape,
) {
    CORAIL(Shape.ROND),
    INDIGO(Shape.LOSANGE),
    SAFRAN(Shape.CARRE),
    MENTHE(Shape.TRIANGLE),
    PRUNE(Shape.GOUTTE),
    CIEL(Shape.HEXAGONE),
    TERRE(Shape.FLEUR),
}

/**
 * Un fil : il porte au plus [capacity] perles, empilées de bas en haut dans [beads] (la dernière est
 * celle du bout, la seule qu'on peut prendre). Un fil fermé par un fermoir ([lock]) ne donne ni ne
 * reçoit rien tant que le collier de cette sorte n'est pas terminé.
 */
data class Strand(
    val capacity: Int,
    val beads: List<Kind> = emptyList(),
    val lock: Kind? = null,
)

/** Un coup : la perle du bout du fil [from] passe au bout du fil [to]. */
data class Move(
    val from: Int,
    val to: Int,
)

/**
 * Un niveau : les fils de départ. Si [hidden], seules les perles du bout se voient au départ ; les
 * autres se découvrent quand elles arrivent au bout de leur fil.
 */
data class Level(
    val strands: List<Strand>,
    val hidden: Boolean = false,
) {
    /** Nombre de perles de chaque sorte (par rang de [Kind]). */
    val counts: IntArray = IntArray(Kind.entries.size).also { c -> strands.forEach { s -> s.beads.forEach { c[it.ordinal]++ } } }

    /** Les sortes présentes, dans l'ordre. */
    val kinds: List<Kind> = Kind.entries.filter { counts[it.ordinal] > 0 }

    val size: Int get() = strands.size

    fun count(kind: Kind): Int = counts[kind.ordinal]

    val beadCount: Int get() = counts.sum()

    val hasLengths: Boolean get() = strands.map { it.capacity }.distinct().size > 1

    val hasLocks: Boolean get() = strands.any { it.lock != null }

    override fun equals(other: Any?): Boolean = other is Level && other.strands == strands && other.hidden == hidden

    override fun hashCode(): Int = strands.hashCode() * HASH + hidden.hashCode()

    companion object {
        const val MAX_STRANDS = 12
        const val MAX_CAPACITY = 7
        private const val HASH = 31
    }
}
