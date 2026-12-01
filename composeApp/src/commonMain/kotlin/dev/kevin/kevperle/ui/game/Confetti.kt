package dev.kevin.kevperle.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.ui.theme.colors
import kotlin.random.Random

private class Piece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val sway: Float,
    val spin: Float,
    val size: Float,
    val kind: Kind,
)

/** Pluie de perles de toutes les sortes, chacune avec sa forme : deux secondes, puis plus rien n'est dessiné. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val pieces =
        remember {
            val random = Random(SEED)
            List(PIECES) {
                Piece(
                    x = random.nextFloat(),
                    delay = random.nextFloat() * MAX_DELAY,
                    speed = MIN_SPEED + random.nextFloat() * (1f - MIN_SPEED),
                    sway = random.nextFloat() * 2f - 1f,
                    spin = random.nextFloat() * MAX_SPIN,
                    size = MIN_SIZE + random.nextFloat() * (1f - MIN_SIZE),
                    kind = Kind.entries[it % Kind.entries.size],
                )
            }
        }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (time < DURATION_S) {
            time = (withFrameNanos { it } - start) / NANOS
        }
    }
    Canvas(modifier.clearAndSetSemantics {}) {
        if (time >= DURATION_S) return@Canvas
        val unit = size.width * PIECE_WIDTH
        pieces.forEach { p ->
            val t = time - p.delay
            if (t <= 0f) return@forEach
            val y = -unit + t * p.speed * size.height * FALL
            if (y > size.height) return@forEach
            val x = p.x * size.width + p.sway * unit * SWAY * t
            val fade = ((DURATION_S - time) / FADE_S).coerceIn(0f, 1f)
            rotate(p.spin * t, Offset(x, y)) {
                val k = p.kind.colors
                drawBeadMark(p.kind, Offset(x, y), unit * p.size, k.main.copy(alpha = fade), k.dark.copy(alpha = fade))
            }
        }
    }
}

private const val SEED = 2026
private const val PIECES = 56
private const val DURATION_S = 2f
private const val FADE_S = 0.4f
private const val NANOS = 1_000_000_000f
private const val MAX_DELAY = 0.5f
private const val MIN_SPEED = 0.55f
private const val MAX_SPIN = 540f
private const val MIN_SIZE = 0.5f
private const val PIECE_WIDTH = 0.05f
private const val FALL = 0.75f
private const val SWAY = 1.5f
