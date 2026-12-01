package dev.kevin.kevperle.palette

import dev.kevin.kevperle.domain.model.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * La palette est vérifiée, pas supposée : contraste des textes (WCAG), perles distinctes pour les
 * trois daltonismes (en plus de leur forme), couleur d'action unique.
 */
class PaletteTest {
    @Test
    fun `le calcul de contraste suit le WCAG`() {
        assertEquals(21.0, ColorMath.contrast(Palette.WHITE, 0xFF000000), 0.01)
        assertEquals(1.0, ColorMath.contrast(Palette.INK, Palette.INK), 0.001)
        assertEquals(0.0, ColorMath.deltaE(Palette.GOLD, Palette.GOLD, Vision.TRITAN), 1e-9)
        assertTrue(ColorMath.luminance(Palette.WHITE) > ColorMath.luminance(Palette.CREAM))
    }

    @Test
    fun `les textes ont un contraste suffisant sur leurs fonds`() {
        Palette.TEXT_PAIRS.forEach { (name, pair) ->
            val ratio = ColorMath.contrast(pair.first, pair.second)
            assertTrue(ratio >= TEXT_CONTRAST, "$name : $ratio")
        }
    }

    @Test
    fun `les perles restent distinctes pour tous les regards`() {
        val colors = Palette.RULE_COLORS.entries.toList()
        assertEquals(Kind.entries.size + 1, colors.size)
        for (vision in Vision.entries) {
            for (i in colors.indices) {
                for (j in i + 1 until colors.size) {
                    val d = ColorMath.deltaE(colors[i].value, colors[j].value, vision)
                    assertTrue(d >= MIN_DISTANCE, "$vision : ${colors[i].key} et ${colors[j].key} trop proches ($d)")
                }
            }
        }
    }

    @Test
    fun `chaque perle a une ombre plus sombre et un reflet plus clair`() {
        for (kind in Kind.entries) {
            val tone = Palette.bead(kind)
            assertTrue(ColorMath.luminance(tone.dark) < ColorMath.luminance(tone.main), "$kind")
            assertTrue(ColorMath.luminance(tone.light) > ColorMath.luminance(tone.main), "$kind")
            // Le contour sombre détache la perle du fond crème.
            assertTrue(ColorMath.contrast(tone.dark, Palette.CREAM) >= OUTLINE_CONTRAST, "$kind")
        }
    }

    @Test
    fun `rien ne ressemble a la couleur d'action`() {
        val others = Palette.RULE_COLORS.values + listOf(Palette.WOOD, Palette.GOLD, Palette.CREAM, Palette.CLOTH, Palette.DANGER)
        for (vision in listOf(Vision.NORMAL, Vision.DEUTAN, Vision.PROTAN)) {
            others.forEach { c ->
                assertTrue(ColorMath.deltaE(c, Palette.ACTION, vision) >= MIN_DISTANCE, "$vision : ${c.toString(16)}")
            }
        }
    }

    @Test
    fun `le fil et la barre se detachent du pagne`() {
        assertTrue(ColorMath.contrast(Palette.THREAD, Palette.CLOTH) >= GRAPHIC_CONTRAST)
        assertTrue(ColorMath.contrast(Palette.WOOD_DARK, Palette.CLOTH) >= GRAPHIC_CONTRAST)
    }

    private companion object {
        const val TEXT_CONTRAST = 4.5
        const val GRAPHIC_CONTRAST = 3.0
        const val OUTLINE_CONTRAST = 2.0
        const val MIN_DISTANCE = 10.0
    }
}
