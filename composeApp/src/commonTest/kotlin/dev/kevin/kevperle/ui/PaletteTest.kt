package dev.kevin.kevperle.ui

import androidx.compose.ui.graphics.Color
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.palette.Palette
import dev.kevin.kevperle.ui.theme.PerleColors
import dev.kevin.kevperle.ui.theme.colors
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Les contrastes et la lisibilité pour les daltonismes sont testés dans le moteur (`PaletteTest` de
 * `core`) ; ici, on vérifie que l'écran lit bien ces couleurs-là, sans en inventer d'autres.
 */
class PaletteTest {
    @Test
    fun `l'ecran reprend les couleurs verifiees du moteur`() {
        assertEquals(Color(Palette.CREAM), PerleColors.Sand)
        assertEquals(Color(Palette.INK), PerleColors.Ink)
        assertEquals(Color(Palette.ACTION), PerleColors.Action)
        Kind.entries.forEach { kind ->
            val tone = Palette.bead(kind)
            assertEquals(Color(tone.main), kind.colors.main)
            assertEquals(Color(tone.dark), kind.colors.dark)
            assertEquals(Color(tone.light), kind.colors.light)
        }
    }
}
