package dev.kevin.kevperle.palette

import dev.kevin.kevperle.domain.model.Kind

/** Une couleur de perle : teinte, ombre (contour, creux) et reflet. */
data class BeadTone(
    val main: Long,
    val dark: Long,
    val light: Long,
)

/**
 * Palette du jeu, en ARGB, en Kotlin pur pour être vérifiée par les tests du moteur (contraste,
 * daltonismes). L'écran la lit telle quelle. Fond crème, texte brun, bois clair du présentoir,
 * pagne indigo de l'atelier ; une seule couleur d'action (le violet velours des boutons) que rien
 * d'autre n'utilise. Les sept perles restent distinctes pour tous les regards et ont chacune leur forme.
 */
object Palette {
    // Fonds : crème et raphia.
    const val CREAM = 0xFFF7EEDC
    const val CREAM_DEEP = 0xFFEADBBE
    const val CREAM_LINE = 0xFFD5BE96
    const val PAPER = 0xFFFFFAF0

    // Textes : brun.
    const val INK = 0xFF4A2B1A
    const val INK_SOFT = 0xFF6B4E3A
    const val INK_FAINT = 0x666B4E3A

    // Action (boutons seulement) : violet velours d'écrin.
    const val ACTION = 0xFF8E3B9E
    const val ACTION_LIGHT = 0xFFB86FCB
    const val ACTION_DEEP = 0xFF5E2373

    // Récompenses, indices, fermoirs dorés.
    const val GOLD = 0xFFFFC53D
    const val GOLD_DEEP = 0xFFC98A0B
    const val GOLD_LIGHT = 0xFFFFE7A3

    // Le présentoir : bois et fil de coton.
    const val WOOD = 0xFFB0743E
    const val WOOD_DARK = 0xFF7A4A22
    const val WOOD_LIGHT = 0xFFD9A46A
    const val THREAD = 0xFF8C6B52

    // Le pagne de l'atelier, derrière le présentoir.
    const val CLOTH = 0xFFE6D4B5
    const val CLOTH_MOTIF = 0xFFD8C29C

    // Refus et danger.
    const val DANGER = 0xFFC0392B

    // Perle encore cachée.
    const val MYSTERY = 0xFFB9ADA0
    const val MYSTERY_DARK = 0xFF7D6F62

    const val WHITE = 0xFFFFFFFF
    const val SHADOW = 0x33301808
    const val SCRIM = 0xB82A1608
    const val SCRIM_SOLID = 0xFF2A1608

    /** Les sept perles. */
    fun bead(kind: Kind): BeadTone =
        when (kind) {
            Kind.CORAIL -> BeadTone(0xFFE2553F, 0xFF9E2E1C, 0xFFF7A08F)
            Kind.INDIGO -> BeadTone(0xFF2B3F9E, 0xFF17235E, 0xFF7F8FE0)
            Kind.SAFRAN -> BeadTone(0xFFF7C31E, 0xFFA87C00, 0xFFFFE58A)
            Kind.MENTHE -> BeadTone(0xFF2E9E5B, 0xFF16613A, 0xFF8BD8A8)
            Kind.PRUNE -> BeadTone(0xFFB03A8C, 0xFF6E1D57, 0xFFE58BC9)
            Kind.CIEL -> BeadTone(0xFF5CC8E8, 0xFF1F7E9C, 0xFFB5EAF7)
            Kind.TERRE -> BeadTone(0xFF7A4A26, 0xFF4A2A12, 0xFFC08A5E)
        }

    /** Couleurs qui portent une règle et doivent rester distinctes pour tous les regards. */
    val RULE_COLORS: Map<String, Long> =
        Kind.entries.associate { it.name to bead(it).main } + ("cachée" to MYSTERY)

    /** Paires texte / fond utilisées à l'écran : contraste de 4,5:1 au moins. */
    val TEXT_PAIRS: Map<String, Pair<Long, Long>> =
        mapOf(
            "encre sur papier" to (INK to PAPER),
            "encre sur crème" to (INK to CREAM),
            "encre sur crème foncé" to (INK to CREAM_DEEP),
            "encre sur pagne" to (INK to CLOTH),
            "encre sur or" to (INK to GOLD),
            "encre douce sur papier" to (INK_SOFT to PAPER),
            "encre douce sur crème" to (INK_SOFT to CREAM),
            "encre douce sur crème foncé" to (INK_SOFT to CREAM_DEEP),
            "blanc sur le bouton" to (WHITE to ACTION_DEEP),
            "blanc sur le voile" to (WHITE to SCRIM_SOLID),
            "point d'interrogation sur perle cachée" to (INK to MYSTERY),
        )
}
