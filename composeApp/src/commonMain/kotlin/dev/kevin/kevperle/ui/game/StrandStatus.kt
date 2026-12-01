package dev.kevin.kevperle.ui.game

import androidx.compose.runtime.Composable
import dev.kevin.kevperle.game.GameUiState
import dev.kevin.kevperle.resources.Res
import dev.kevin.kevperle.resources.bead_hidden
import dev.kevin.kevperle.resources.strand_advised
import dev.kevin.kevperle.resources.strand_closed
import dev.kevin.kevperle.resources.strand_label
import dev.kevin.kevperle.resources.strand_locked
import dev.kevin.kevperle.resources.strand_selected
import dev.kevin.kevperle.resources.strand_target
import dev.kevin.kevperle.resources.strand_top
import dev.kevin.kevperle.ui.text.beadName
import org.jetbrains.compose.resources.stringResource

/**
 * Ce qu'un lecteur d'écran dit d'un fil : son nom et sa charge (« Fil 2, 3 perles sur 4 »), puis son
 * état (la perle du bout, collier fini, fermoir, perle levée, cible possible, conseillé).
 */
@Composable
fun strandDescription(
    state: GameUiState,
    strand: Int,
): Pair<String, String> {
    val game = state.game
    val pile = game.piles[strand]
    val label = stringResource(Res.string.strand_label, strand + 1, pile.size, game.level.strands[strand].capacity)
    val parts = ArrayList<String>()
    val top = pile.lastOrNull()
    if (top != null) {
        val name = if (game.isHidden(strand, pile.lastIndex)) stringResource(Res.string.bead_hidden) else beadName(top)
        parts += stringResource(Res.string.strand_top, name)
    }
    if (game.isClosed(strand)) parts += stringResource(Res.string.strand_closed)
    val lock = game.level.strands[strand].lock
    if (lock != null && game.isLocked(strand)) parts += stringResource(Res.string.strand_locked, beadName(lock))
    if (state.selected == strand) parts += stringResource(Res.string.strand_selected)
    if (strand in state.targets) parts += stringResource(Res.string.strand_target)
    if (state.guide == strand) parts += stringResource(Res.string.strand_advised)
    return label to parts.joinToString(", ")
}
