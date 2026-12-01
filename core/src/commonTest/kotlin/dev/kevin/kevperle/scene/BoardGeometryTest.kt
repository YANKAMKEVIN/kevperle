package dev.kevin.kevperle.scene

import dev.kevin.kevperle.LOCKED
import dev.kevin.kevperle.TRAP
import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.strand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardGeometryTest {
    /** Un téléphone de 360 x 560 dp de plateau, à 3 pixels par dp. */
    private val w = 1080f
    private val h = 1680f
    private val density = 3f

    @Test
    fun `cinq fils tiennent sur une rangee - au-dela deux`() {
        assertEquals(1, BoardGeometry(w, h, LOCKED).rows)
        assertEquals(4, BoardGeometry(w, h, LOCKED).perRow)
        val big = Campaign.level(60)
        val g = BoardGeometry(w, h, big)
        assertEquals(2, g.rows)
        assertEquals((big.size + 1) / 2, g.perRow)
        // La seconde rangée est sous la première.
        assertTrue(g.rowTop(big.size - 1) > g.rowTop(0))
    }

    @Test
    fun `chaque fil a une cible d'au moins 44 dp et les cibles ne se chevauchent pas`() {
        for (n in listOf(1, 4, 20, 40, 60)) {
            val level = Campaign.level(n)
            val g = BoardGeometry(w, h, level)
            for (i in level.strands.indices) {
                val box = g.hit(i)
                assertTrue(box.width / density >= MIN_TARGET_DP && box.height / density >= MIN_TARGET_DP, "niveau $n fil $i")
                assertEquals(i, g.strandAt(Pt(box.left + box.width / 2, box.top + box.height / 2)))
                for (j in level.strands.indices) {
                    val other = g.hit(j)
                    val overlapX = minOf(box.left + box.width, other.left + other.width) - maxOf(box.left, other.left)
                    val overlapY = minOf(box.top + box.height, other.top + other.height) - maxOf(box.top, other.top)
                    if (j != i) assertTrue(overlapX <= 0.5f || overlapY <= 0.5f, "niveau $n fils $i et $j")
                }
                // Toute la colonne du fil répond, de la barre à la perle levée.
                assertEquals(i, g.strandAt(g.bead(i, 0)))
                assertEquals(i, g.strandAt(g.hover(i)))
            }
        }
        assertEquals(-1, BoardGeometry(w, h, TRAP).strandAt(Pt(-5f, -5f)))
    }

    @Test
    fun `les perles s'empilent depuis la barre et la perle levee flotte au-dessus`() {
        val g = BoardGeometry(w, h, TRAP)
        for (i in TRAP.strands.indices) {
            val bottom = g.bead(i, 0)
            val next = g.bead(i, 1)
            assertTrue(bottom.y < g.barY(i))
            assertTrue(next.y < bottom.y)
            assertEquals(bottom.x, next.x)
            assertTrue(g.threadTop(i) < g.bead(i, TRAP.strands[i].capacity - 1).y)
            assertTrue(g.hover(i).y < g.threadTop(i))
            // Tout reste dans la rangée.
            assertTrue(g.hover(i).y - g.bead / 2 >= g.rowTop(i))
        }
        // Un fil plus long monte plus haut.
        assertTrue(g.threadTop(0) < g.threadTop(2))
    }

    @Test
    fun `tout tient dans un ecran etroit ou plat`() {
        for ((width, height) in listOf(720f to 1900f, 1600f to 700f)) {
            val level = Campaign.level(60)
            val g = BoardGeometry(width, height, level)
            for (i in level.strands.indices) {
                val box = g.hit(i)
                assertTrue(box.left >= 0f && box.left + box.width <= width + 0.5f, "fil $i")
                assertTrue(g.hover(i).y - g.bead / 2 >= g.rowTop(i) - 0.5f, "fil $i")
                assertTrue(g.barY(i) <= g.rowTop(i) + g.rowHeight)
            }
        }
    }

    @Test
    fun `le vol suit un arc au-dessus des deux fils`() {
        val g = BoardGeometry(w, h, Level(listOf(strand(4), strand(4))))
        val from = g.bead(0, 0)
        val to = g.bead(1, 0)
        assertEquals(from, g.flight(from, to, 0f))
        assertEquals(to.x, g.flight(from, to, 1f).x, 0.01f)
        assertEquals(to.y, g.flight(from, to, 1f).y, 0.01f)
        val mid = g.flight(from, to, 0.5f)
        assertTrue(mid.y < from.y && mid.x > from.x && mid.x < to.x)
        assertEquals(0.5f, BoardGeometry.easeInOut(0.5f), 0.001f)
        assertEquals(1f, BoardGeometry.easeOut(1f))
    }

    private companion object {
        const val MIN_TARGET_DP = 44f
    }
}
