package dev.kevin.kevperle.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Shape
import dev.kevin.kevperle.ui.theme.PerleColors
import dev.kevin.kevperle.ui.theme.colors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Une perle de diamètre [size] centrée sur [center] : la teinte de sa sorte, un contour sombre,
 * un reflet, le trou du fil, et surtout sa forme (ronde, losange, carrée, triangle, goutte, six pans,
 * fleur) : on la reconnaît sans les couleurs. [kind] `null` dessine une perle cachée (« ? »).
 * [squash] (0..1) l'aplatit horizontalement (perle qui se retourne).
 */
fun DrawScope.drawBead(
    kind: Kind?,
    center: Offset,
    size: Float,
    alpha: Float = 1f,
    squash: Float = 1f,
) {
    if (alpha <= 0f) return
    scale(squash.coerceAtLeast(MIN_SQUASH), 1f, center) {
        drawCircle(
            PerleColors.Shadow.copy(alpha = PerleColors.Shadow.alpha * alpha),
            size * SHADOW_R,
            center + Offset(0f, size * SHADOW_DY),
        )
        if (kind == null) {
            hidden(center, size, alpha)
        } else {
            val colors = kind.colors
            val path = beadPath(kind.shape, center, size)
            drawPath(path, colors.main.copy(alpha = alpha))
            drawPath(path, colors.dark.copy(alpha = alpha), style = Stroke(size * OUTLINE, join = StrokeJoin.Round))
            drawCircle(colors.light.copy(alpha = HIGHLIGHT * alpha), size * GLOSS_R, center + Offset(-size * GLOSS_DX, -size * GLOSS_DY))
            drawCircle(colors.dark.copy(alpha = HOLE * alpha), size * HOLE_R, center)
        }
    }
}

/** Perle cachée : grise et ronde, marquée d'un point d'interrogation. */
private fun DrawScope.hidden(
    center: Offset,
    size: Float,
    alpha: Float,
) {
    drawCircle(PerleColors.Mystery.copy(alpha = alpha), size * BODY_R, center)
    drawCircle(PerleColors.MysteryDark.copy(alpha = alpha), size * BODY_R, center, style = Stroke(size * OUTLINE))
    drawQuestionMark(center, size * QUESTION, PerleColors.Ink.copy(alpha = alpha))
}

/** Contour de la perle, dans le carré de côté [size] centré sur [c]. */
fun beadPath(
    shape: Shape,
    c: Offset,
    size: Float,
): Path {
    val h = size / 2
    return Path().apply {
        when (shape) {
            Shape.ROND -> addOval(square(c, h * ROUND))
            Shape.CARRE ->
                addRoundRect(
                    RoundRect(square(c, h * SQUARE), CornerRadius(h * SQUARE_CORNER)),
                )
            Shape.LOSANGE -> polygon(c, h * DIAMOND_W, h, listOf(0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f))
            Shape.TRIANGLE -> polygon(c, h, h, listOf(0f to -0.95f, 0.98f to 0.75f, -0.98f to 0.75f))
            Shape.HEXAGONE -> polygon(c, h * HEX, h * HEX, (0 until HEX_SIDES).map { corner(it, HEX_SIDES, -PI / 2) })
            Shape.GOUTTE -> drop(c, h)
            Shape.FLEUR -> flower(c, h)
        }
    }
}

private fun corner(
    i: Int,
    n: Int,
    start: Double,
): Pair<Float, Float> {
    val a = start + i * 2 * PI / n
    return cos(a).toFloat() to sin(a).toFloat()
}

private fun Path.polygon(
    c: Offset,
    rx: Float,
    ry: Float,
    points: List<Pair<Float, Float>>,
) {
    points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(c.x + x * rx, c.y + y * ry) else lineTo(c.x + x * rx, c.y + y * ry) }
    close()
}

/** Goutte : pointe en haut, ventre rond en bas. */
private fun Path.drop(
    c: Offset,
    h: Float,
) {
    moveTo(c.x, c.y - h * DROP_TOP)
    cubicTo(c.x + h * DROP_SHOULDER, c.y - h * DROP_NECK, c.x + h * DROP_BELLY, c.y, c.x + h * DROP_BELLY, c.y + h * DROP_LOW)
    cubicTo(c.x + h * DROP_BELLY, c.y + h, c.x - h * DROP_BELLY, c.y + h, c.x - h * DROP_BELLY, c.y + h * DROP_LOW)
    cubicTo(c.x - h * DROP_BELLY, c.y, c.x - h * DROP_SHOULDER, c.y - h * DROP_NECK, c.x, c.y - h * DROP_TOP)
    close()
}

/** Fleur : cinq pétales ronds autour d'un cœur. */
private fun Path.flower(
    c: Offset,
    h: Float,
) {
    for (i in 0 until PETALS) {
        val (x, y) = corner(i, PETALS, -PI / 2)
        addOval(square(Offset(c.x + x * h * PETAL_AT, c.y + y * h * PETAL_AT), h * PETAL_R))
    }
    addOval(square(c, h * HEART_R))
}

/** Point d'interrogation des perles cachées, dans un carré de côté [size]. */
fun DrawScope.drawQuestionMark(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val hook =
        Path().apply {
            moveTo(center.x - h * 0.45f, center.y - h * 0.4f)
            cubicTo(
                center.x - h * 0.45f,
                center.y - h * 1.1f,
                center.x + h * 0.6f,
                center.y - h * 1.1f,
                center.x + h * 0.5f,
                center.y - h * 0.4f,
            )
            cubicTo(center.x + h * 0.45f, center.y - h * 0.05f, center.x, center.y - h * 0.05f, center.x, center.y + h * 0.3f)
        }
    drawPath(hook, color, style = Stroke(width = size * 0.16f, cap = StrokeCap.Round))
    drawCircle(color, size * 0.1f, Offset(center.x, center.y + h * 0.75f))
}

/** Petite perle sans ombre (fermoirs, écrin, confettis). */
fun DrawScope.drawBeadMark(
    kind: Kind,
    center: Offset,
    size: Float,
    color: Color = kind.colors.main,
    outline: Color = kind.colors.dark,
) {
    val path = beadPath(kind.shape, center, size)
    drawPath(path, color)
    drawPath(path, outline, style = Stroke(size * OUTLINE, join = StrokeJoin.Round))
}

/** Carré de demi-côté [half] centré sur [c]. */
private fun square(
    c: Offset,
    half: Float,
): Rect = Rect(c - Offset(half, half), Size(half * 2, half * 2))

private const val MIN_SQUASH = 0.05f
private const val SHADOW_R = 0.44f
private const val SHADOW_DY = 0.07f
private const val OUTLINE = 0.07f
private const val HIGHLIGHT = 0.85f
private const val GLOSS_R = 0.09f
private const val GLOSS_DX = 0.13f
private const val GLOSS_DY = 0.1f
private const val HOLE = 0.45f
private const val HOLE_R = 0.055f
private const val BODY_R = 0.45f
private const val QUESTION = 0.5f
private const val ROUND = 0.92f
private const val SQUARE = 0.82f
private const val SQUARE_CORNER = 0.22f
private const val DIAMOND_W = 0.9f
private const val HEX = 0.95f
private const val HEX_SIDES = 6
private const val DROP_TOP = 1f
private const val DROP_SHOULDER = 0.3f
private const val DROP_NECK = 0.55f
private const val DROP_BELLY = 0.78f
private const val DROP_LOW = 0.35f
private const val PETALS = 5
private const val PETAL_AT = 0.52f
private const val PETAL_R = 0.42f
private const val HEART_R = 0.45f
