package dev.kevin.kevperle.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import dev.kevin.kevperle.game.GameUiState
import dev.kevin.kevperle.scene.BoardGeometry
import dev.kevin.kevperle.scene.BoardScene
import dev.kevin.kevperle.scene.Pt
import dev.kevin.kevperle.ui.components.LocalAnimated
import dev.kevin.kevperle.ui.components.PerleIcons
import dev.kevin.kevperle.ui.theme.Dimens
import dev.kevin.kevperle.ui.theme.PerleColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Ce que le dessin d'une image doit savoir en plus de la scène. */
private class Marks(
    /** Fil désigné par l'indice ou la main du tutoriel. */
    val guide: Int?,
    /** Fil qui vient de refuser un geste, et l'instant du refus. */
    val refused: Int?,
    val flashAt: Long,
    /** Le tutoriel assombrit les fils qui ne servent pas au geste montré. */
    val spotlight: Set<Int>?,
)

/**
 * Le présentoir : les fils plantés dans leur barre de bois et leurs perles, dessinés d'après la scène
 * à l'instant présent. Il ne redessine en continu que pendant qu'une animation court (ou que la main
 * du tutoriel bat la mesure) ; au repos, il ne coûte rien. Chaque fil est aussi une cible tactile
 * de toute la hauteur de sa colonne, et un élément lisible par un lecteur d'écran.
 */
@Composable
fun BoardView(
    state: GameUiState,
    scene: BoardScene,
    now: () -> Long,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = state.game.level
    val animated = LocalAnimated.current
    val guide = state.guide
    var frame by remember { mutableLongStateOf(now()) }
    var flashAt by remember { mutableLongStateOf(LONG_AGO) }
    LaunchedEffect(state.refused?.stamp) { if (state.refused != null) flashAt = now() }
    val pulsing = animated && guide != null
    LaunchedEffect(state.game, state.selected, state.refused?.stamp, pulsing) {
        do {
            withFrameNanos { }
            val t = now()
            frame = t
        } while (scene.animating(t) || pulsing || (animated && t < flashAt + FLASH_MS))
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val g =
            remember(constraints.maxWidth, constraints.maxHeight, level) {
                BoardGeometry(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), level)
            }
        val marks =
            Marks(
                guide = guide,
                refused = state.refused?.strand,
                flashAt = flashAt,
                spotlight = state.pointAt?.let { setOf(it.from, it.to) },
            )
        Canvas(Modifier.fillMaxSize().testTag("plateau")) {
            drawBoard(g, state, scene, frame, marks, animated)
        }
        level.strands.indices.forEach { i -> StrandTarget(i, g, state, onTap) }
        if (guide != null) {
            val tip = g.bead(guide, (state.game.piles[guide].size - 1).coerceAtLeast(0))
            val bob = if (animated) sin(frame % BOB_MS / BOB_MS.toFloat() * 2 * PI.toFloat()) else 0f
            val hand = with(density) { Dimens.hand.toPx() }
            Icon(
                PerleIcons.Hand,
                contentDescription = null,
                tint = PerleColors.Ink,
                modifier =
                    Modifier
                        .offset { IntOffset((tip.x - hand * HAND_TIP_X).roundToInt(), (tip.y - hand * HAND_TIP_Y).roundToInt()) }
                        .size(Dimens.hand)
                        .graphicsLayer { translationY = bob * hand * BOB_AMOUNT },
            )
        }
    }
}

/** Cible tactile d'un fil : toute sa colonne, de la barre jusqu'au-dessus de son bout. */
@Composable
private fun StrandTarget(
    strand: Int,
    g: BoardGeometry,
    state: GameUiState,
    onTap: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val box = g.hit(strand)
    val (label, status) = strandDescription(state, strand)
    Box(
        Modifier
            .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
            .size(with(density) { box.width.toDp() }, with(density) { box.height.toDp() })
            .testTag("fil-$strand")
            .semantics {
                contentDescription = label
                stateDescription = status
            }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
            ) { onTap(strand) },
    )
}

private fun DrawScope.drawBoard(
    g: BoardGeometry,
    state: GameUiState,
    scene: BoardScene,
    t: Long,
    marks: Marks,
    animated: Boolean,
) {
    val game = state.game
    val level = game.level
    drawDisplay(g, level)
    val beat = if (animated) (sin(t % GLOW_MS / GLOW_MS.toFloat() * 2 * PI.toFloat()) + 1f) / 2f else 1f
    val flash = if (animated) (1f - (t - marks.flashAt).toFloat() / FLASH_MS).coerceIn(0f, 1f) else 0f
    for (i in level.strands.indices) {
        val dim = marks.spotlight?.let { i !in it } ?: false
        when {
            i == marks.refused && flash > 0f -> drawColumnGlow(g, i, PerleColors.Danger, flash)
            i == marks.guide -> drawColumnGlow(g, i, PerleColors.Sun, GLOW_MIN + (1f - GLOW_MIN) * beat)
            i in state.targets -> drawColumnGlow(g, i, PerleColors.Sun, TARGET_GLOW)
        }
        drawStrand(g, state, scene, i, t)
        if (dim) {
            val box = g.hit(i)
            drawRect(PerleColors.Scrim.copy(alpha = SPOT_DIM), Offset(box.left, box.top), Size(box.width, box.height))
        }
    }
    // Les perles en vol passent par-dessus tout le reste.
    scene.flying(t).forEach { pose ->
        val f = pose.flight
        val from = if (f.lifted) g.hover(f.from) else g.bead(f.from, f.fromIndex)
        val p = g.flight(from, g.bead(f.to, f.toIndex), pose.progress)
        drawBead(f.kind, Offset(p.x, p.y), g.bead)
    }
}

/** Un fil, ses perles (la levée flotte au-dessus, la découverte se retourne) et son fermoir. */
private fun DrawScope.drawStrand(
    g: BoardGeometry,
    state: GameUiState,
    scene: BoardScene,
    i: Int,
    t: Long,
) {
    val game = state.game
    val strand = game.level.strands[i]
    val pile = game.piles[i]
    val bump = scene.bumping(i, t)
    val dx = if (bump >= 0f) sin(bump * PI.toFloat() * SHAKES) * (1f - bump) * g.bead * SHAKE else 0f
    val closing = scene.closing(i, t)
    drawThread(g, i, strand.capacity, pile.size, dx, if (closing >= 0f) PerleColors.SunDeep else PerleColors.Thread)
    val reveal = scene.revealing(i, t)
    pile.forEachIndexed { index, kind ->
        if (scene.landing(i, index, t)) return@forEachIndexed
        val top = index == pile.lastIndex
        val rest = g.bead(i, index)
        val lift = if (top) scene.lift(i, t) else 0f
        val at = lerp(rest, g.hover(i), lift)
        val hidden = game.isHidden(i, index)
        if (top && reveal >= 0f) {
            // Retournement : la face grise s'efface de profil, la vraie perle apparaît.
            val squash = abs(cos(reveal * PI.toFloat()))
            drawBead(if (reveal < HALF) null else kind, Offset(at.x + dx, at.y), g.bead, squash = squash)
        } else {
            drawBead(if (hidden) null else kind, Offset(at.x + dx, at.y), g.bead)
        }
    }
    val clasp = Offset(g.strandX(i) + dx, g.threadTop(i))
    if (closing >= 0f) drawGoldClasp(clasp, g.bead, closing)
    val lock = strand.lock
    if (lock != null) {
        val opening = scene.unlocking(i, t)
        if (opening < 1f) drawLockClasp(clasp, g.bead, lock, opening)
    }
}

private fun lerp(
    a: Pt,
    b: Pt,
    f: Float,
): Pt = if (f <= 0f) a else Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)

private const val LONG_AGO = -100_000L
private const val FLASH_MS = 700L
private const val GLOW_MS = 1100L
private const val GLOW_MIN = 0.35f
private const val TARGET_GLOW = 0.55f
private const val BOB_MS = 900L
private const val BOB_AMOUNT = 0.14f
private const val HAND_TIP_X = 0.38f
private const val HAND_TIP_Y = 0.12f
private const val SPOT_DIM = 0.42f
private const val SHAKES = 6f
private const val SHAKE = 0.14f
private const val HALF = 0.5f
