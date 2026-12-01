package dev.kevin.kevperle.scene

import dev.kevin.kevperle.domain.model.Level
import kotlin.math.ceil
import kotlin.math.min

data class Pt(
    val x: Float,
    val y: Float,
)

/** Rectangle en pixels (cible tactile d'un fil). */
data class Box(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun contains(p: Pt): Boolean = p.x >= left && p.x < left + width && p.y >= top && p.y < top + height
}

/**
 * Géométrie du présentoir pour une surface de [width] x [height] pixels. Les fils sont plantés
 * debout dans une barre de bois, sur une rangée (cinq fils au plus) ou deux ; les perles s'empilent
 * depuis la barre, et la perle levée flotte au-dessus du bout de son fil. Un fil plus long se voit
 * plus haut : la longueur est lisible d'un coup d'œil.
 */
class BoardGeometry(
    val width: Float,
    val height: Float,
    private val level: Level,
) {
    val rows: Int = if (level.size <= PER_ROW) 1 else 2
    val perRow: Int = ceil(level.size / rows.toFloat()).toInt().coerceAtLeast(1)
    private val maxCap: Int = level.strands.maxOfOrNull { it.capacity } ?: 1
    private val margin = width * MARGIN

    /** Largeur de la colonne d'un fil (aussi la largeur de sa cible tactile). */
    val pitch: Float = (width - 2 * margin) / perRow
    val rowHeight: Float = height / rows

    /** Diamètre d'une perle. */
    val bead: Float = min(min(pitch * BEAD_SHARE, rowHeight / (maxCap * STEP + HEAD_ROOM)), width * MAX_BEAD)
    private val step = bead * STEP

    private fun row(strand: Int): Int = strand / perRow

    private fun inRow(row: Int): Int = if (row < rows - 1) perRow else level.size - perRow * (rows - 1)

    fun rowTop(strand: Int): Float = row(strand) * rowHeight

    /** Haut de la barre de bois de la rangée du fil. */
    fun barY(strand: Int): Float = rowTop(strand) + rowHeight - bead * BAR_PAD

    fun strandX(strand: Int): Float {
        val r = row(strand)
        val left = (width - inRow(r) * pitch) / 2
        return left + (strand - r * perRow + HALF) * pitch
    }

    /** Centre de la perle de rang [index] (0 = en bas) sur le fil [strand]. */
    fun bead(
        strand: Int,
        index: Int,
    ): Pt = Pt(strandX(strand), barY(strand) - bead * (HALF + BASE_GAP) - index * step)

    /** Bout du fil : un peu au-dessus de sa dernière place. */
    fun threadTop(strand: Int): Float = bead(strand, level.strands[strand].capacity - 1).y - bead * THREAD_OVER

    /** Où flotte la perle levée, au-dessus du bout du fil. */
    fun hover(strand: Int): Pt = Pt(strandX(strand), threadTop(strand) - bead * HOVER_GAP)

    /** Cible tactile : toute la colonne du fil dans sa rangée. */
    fun hit(strand: Int): Box = Box(strandX(strand) - pitch / 2, rowTop(strand), pitch, rowHeight)

    /** Fil sous le point [p], ou -1. */
    fun strandAt(p: Pt): Int = level.strands.indices.firstOrNull { hit(it).contains(p) } ?: -1

    /**
     * Position d'une perle en vol, de [from] à [to], à l'avancement [t] (0..1) : un arc qui passe
     * au-dessus des deux fils, accéléré au départ et freiné à l'arrivée.
     */
    fun flight(
        from: Pt,
        to: Pt,
        t: Float,
    ): Pt {
        val e = easeInOut(t.coerceIn(0f, 1f))
        val cx = (from.x + to.x) / 2
        val cy = min(from.y, to.y) - bead * ARC
        val u = 1 - e
        return Pt(u * u * from.x + 2 * u * e * cx + e * e * to.x, u * u * from.y + 2 * u * e * cy + e * e * to.y)
    }

    companion object {
        const val PER_ROW = 5
        private const val MARGIN = 0.03f
        private const val BEAD_SHARE = 0.62f
        private const val MAX_BEAD = 0.13f
        private const val STEP = 0.94f
        private const val HEAD_ROOM = 3.1f
        private const val BAR_PAD = 0.55f
        private const val BASE_GAP = 0.12f
        private const val THREAD_OVER = 0.8f
        private const val HOVER_GAP = 0.75f
        private const val ARC = 1.1f
        private const val HALF = 0.5f

        fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t)

        fun easeInOut(t: Float): Float = if (t < HALF) 2 * t * t else 1 - 2 * (1 - t) * (1 - t)
    }
}
