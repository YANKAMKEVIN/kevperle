package dev.kevin.kevperle.ui.theme

import androidx.compose.ui.graphics.Color
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.palette.Palette

/**
 * Couleurs de l'écran, lues dans la palette du moteur (où contrastes et daltonismes sont testés).
 * Fond crème, texte brun, bois du présentoir, pagne de l'atelier ; le vert émeraude est réservé à
 * l'action. Les sept perles ont chacune leur couleur ET leur forme.
 */
object PerleColors {
    val Sand = Color(Palette.CREAM)
    val SandDeep = Color(Palette.CREAM_DEEP)
    val SandLine = Color(Palette.CREAM_LINE)
    val Paper = Color(Palette.PAPER)
    val Ink = Color(Palette.INK)
    val InkSoft = Color(Palette.INK_SOFT)
    val InkFaint = Color(Palette.INK_FAINT)
    val Action = Color(Palette.ACTION)
    val ActionLight = Color(Palette.ACTION_LIGHT)
    val ActionDeep = Color(Palette.ACTION_DEEP)
    val Sun = Color(Palette.GOLD)
    val SunDeep = Color(Palette.GOLD_DEEP)
    val SunLight = Color(Palette.GOLD_LIGHT)
    val Danger = Color(Palette.DANGER)
    val Wood = Color(Palette.WOOD)
    val WoodDark = Color(Palette.WOOD_DARK)
    val WoodLight = Color(Palette.WOOD_LIGHT)
    val Thread = Color(Palette.THREAD)
    val Cloth = Color(Palette.CLOTH)
    val ClothMotif = Color(Palette.CLOTH_MOTIF)
    val Mystery = Color(Palette.MYSTERY)
    val MysteryDark = Color(Palette.MYSTERY_DARK)
    val White = Color(Palette.WHITE)
    val Shadow = Color(Palette.SHADOW)
    val Scrim = Color(Palette.SCRIM)
}

/** Couleur d'une perle, son ombre et son reflet. */
data class BeadColors(
    val main: Color,
    val dark: Color,
    val light: Color,
)

val Kind.colors: BeadColors
    get() = Palette.bead(this).let { BeadColors(Color(it.main), Color(it.dark), Color(it.light)) }
