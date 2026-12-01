package dev.kevin.kevperle.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.ui.game.drawBeadMark
import dev.kevin.kevperle.ui.theme.PerleColors

/** Humeurs d'Awa, la pintade perlière mascotte. */
enum class Mood { HAPPY, CHEER, SAD }

/**
 * Awa, la pintade perlière : plumage ardoise semé de points blancs (des perles, déjà), casque de corne,
 * barbillons rouges, et autour du cou le collier qu'elle vient d'enfiler. Dessinée en code, elle reste
 * nette à toutes les tailles : contente à l'accueil, ailes levées à la victoire, tête basse à l'échec.
 */
@Composable
fun Mascot(
    mood: Mood,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.clearAndSetSemantics {}) { drawMascot(mood) }
}

@Suppress("LongMethod")
private fun DrawScope.drawMascot(mood: Mood) {
    val u = size.minDimension / UNITS
    val left = (size.width - UNITS * u) / 2
    val top = (size.height - UNITS * u) / 2

    fun at(
        x: Float,
        y: Float,
    ) = Offset(left + x * u, top + y * u)

    fun oval(
        color: Color,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
    ) = drawOval(color, at(x - w / 2, y - h / 2), Size(w * u, h * u))

    val sad = mood == Mood.SAD
    val headY = if (sad) 38f else 33f
    // Ombre au sol et pattes.
    oval(PerleColors.Shadow, 50f, 94f, 62f, 7f)
    for (x in listOf(42f, 58f)) {
        drawLine(MascotColors.Leg, at(x, 82f), at(x, 93f), 3f * u, StrokeCap.Round)
        drawLine(MascotColors.Leg, at(x, 93f), at(x - 4f, 95f), 2.4f * u, StrokeCap.Round)
        drawLine(MascotColors.Leg, at(x, 93f), at(x + 4f, 95f), 2.4f * u, StrokeCap.Round)
    }
    // Ailes : au repos, levées de joie, ou tombantes.
    val wingY =
        when (mood) {
            Mood.HAPPY -> 64f
            Mood.CHEER -> 48f
            Mood.SAD -> 72f
        }
    oval(MascotColors.BodyDark, 17f, wingY, 20f, 30f)
    oval(MascotColors.BodyDark, 83f, wingY, 20f, 30f)
    // Corps rond, semé de perles blanches.
    oval(MascotColors.BodyDark, 50f, 66f, 68f, 50f)
    oval(MascotColors.Body, 50f, 65f, 64f, 46f)
    speckles(left, top, u)
    // Cou et tête nue, bleu pâle.
    oval(MascotColors.Neck, 50f, headY + 12f, 18f, 16f)
    drawCircle(MascotColors.Face, 15f * u, at(50f, headY))
    // Casque de corne.
    val casque =
        Path().apply {
            moveTo(left + 44f * u, top + (headY - 12f) * u)
            quadraticTo(left + 50f * u, top + (headY - 28f) * u, left + 56f * u, top + (headY - 12f) * u)
            close()
        }
    drawPath(casque, MascotColors.Casque)
    // Collier de perles autour du cou : une perle de chaque sorte, chacune avec sa forme.
    Kind.entries.forEachIndexed { i, kind ->
        val t = i / (Kind.entries.size - 1f)
        val x = 36f + t * 28f
        val y = headY + 15f + 4f * (1f - (2f * t - 1f) * (2f * t - 1f))
        drawBeadMark(kind, at(x, y), 6.8f * u)
    }
    // Yeux.
    val gaze =
        when (mood) {
            Mood.HAPPY -> Offset.Zero
            Mood.CHEER -> Offset(0f, -1.2f * u)
            Mood.SAD -> Offset(0f, 1.4f * u)
        }
    for (x in listOf(43.5f, 56.5f)) {
        drawCircle(PerleColors.White, 4.6f * u, at(x, headY - 2f))
        drawCircle(PerleColors.Ink, 2.6f * u, at(x, headY - 2f) + gaze)
        drawCircle(PerleColors.White, 0.9f * u, at(x - 0.9f, headY - 3.1f) + gaze)
    }
    if (sad) {
        drawLine(PerleColors.Ink, at(38.5f, headY - 9f), at(46f, headY - 7f), 1.8f * u, StrokeCap.Round)
        drawLine(PerleColors.Ink, at(61.5f, headY - 9f), at(54f, headY - 7f), 1.8f * u, StrokeCap.Round)
    }
    // Barbillons rouges et bec (ouvert de joie à la victoire).
    oval(MascotColors.Wattle, 45.5f, headY + 10f, 5f, 7f)
    oval(MascotColors.Wattle, 54.5f, headY + 10f, 5f, 7f)
    val beak =
        Path().apply {
            moveTo(left + 46f * u, top + (headY + 2f) * u)
            lineTo(left + 54f * u, top + (headY + 2f) * u)
            lineTo(left + 50f * u, top + (headY + 8f) * u)
            close()
        }
    drawPath(beak, MascotColors.Beak)
    if (mood == Mood.CHEER) {
        val open =
            Path().apply {
                moveTo(left + 47f * u, top + (headY + 5f) * u)
                lineTo(left + 53f * u, top + (headY + 5f) * u)
                lineTo(left + 50f * u, top + (headY + 7f) * u)
                close()
            }
        drawPath(open, PerleColors.Ink)
    }
    drawPath(beak, MascotColors.BeakLine, style = Stroke(0.8f * u))
}

/** Le plumage de pintade : des points blancs en quinconce, dans l'ovale du corps. */
private fun DrawScope.speckles(
    left: Float,
    top: Float,
    u: Float,
) {
    for (row in 0 until DOT_ROWS) {
        val y = 60f + row * 7f
        var x = 26f + if (row % 2 == 0) 0f else 4f
        while (x < 75f) {
            val inside = (x - 50f) * (x - 50f) / 900f + (y - 66f) * (y - 66f) / 420f < 1f
            if (inside) drawCircle(MascotColors.Dot, 1.6f * u, Offset(left + x * u, top + y * u))
            x += 8f
        }
    }
}

private object MascotColors {
    val Body = Color(0xFF46546A)
    val BodyDark = Color(0xFF2C3544)
    val Dot = Color(0xE6FFFFFF)
    val Neck = Color(0xFF9FC1D6)
    val Face = Color(0xFFCFE3EE)
    val Casque = Color(0xFFC9A15A)
    val Wattle = Color(0xFFD8402E)
    val Beak = Color(0xFFF2D9A0)
    val BeakLine = Color(0xFF9C7A3C)
    val Leg = Color(0xFF7A8FA0)
}

private const val UNITS = 100f
private const val DOT_ROWS = 4
