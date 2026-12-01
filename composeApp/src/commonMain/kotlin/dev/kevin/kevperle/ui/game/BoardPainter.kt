package dev.kevin.kevperle.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.scene.BoardGeometry
import dev.kevin.kevperle.ui.theme.PerleColors
import dev.kevin.kevperle.ui.theme.colors

/**
 * Le décor fixe du présentoir : un pagne tendu (losanges discrets, sans motif emprunté) et, pour
 * chaque rangée, une barre de bois où les fils sont plantés.
 */
fun DrawScope.drawDisplay(
    g: BoardGeometry,
    level: Level,
) {
    val pad = g.bead * CLOTH_PAD
    drawRoundRect(PerleColors.Cloth, Offset(pad, pad), Size(g.width - 2 * pad, g.height - 2 * pad), CornerRadius(g.bead * CLOTH_CORNER))
    // Motif du pagne : de petits losanges en quinconce, ton sur ton.
    val stepX = g.bead * MOTIF_STEP
    val stepY = g.bead * MOTIF_STEP * MOTIF_RATIO
    var row = 0
    var y = pad + stepY / 2
    while (y < g.height - pad) {
        var x = pad + stepX / 2 + if (row % 2 == 0) 0f else stepX / 2
        while (x < g.width - pad) {
            drawPath(diamond(Offset(x, y), g.bead * MOTIF_SIZE), PerleColors.ClothMotif)
            x += stepX
        }
        y += stepY
        row++
    }
    for (r in 0 until g.rows) {
        val first = r * g.perRow
        if (first >= level.size) break
        val barY = g.barY(first)
        val h = g.bead * BAR_HEIGHT
        drawRoundRect(PerleColors.Shadow, Offset(pad, barY + h * BAR_SHADOW), Size(g.width - 2 * pad, h), CornerRadius(h / 2))
        drawRoundRect(PerleColors.WoodDark, Offset(pad, barY), Size(g.width - 2 * pad, h), CornerRadius(h / 2))
        drawRoundRect(PerleColors.Wood, Offset(pad, barY), Size(g.width - 2 * pad, h * BAR_FACE), CornerRadius(h / 2))
        drawLine(
            PerleColors.WoodLight,
            Offset(pad + h, barY + h * BAR_GLINT),
            Offset(g.width - pad - h, barY + h * BAR_GLINT),
            h * BAR_GLINT_W,
        )
    }
}

/** Petit losange centré sur [c], de demi-diagonale [r]. */
private fun diamond(
    c: Offset,
    r: Float,
): Path =
    Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + r, c.y)
        lineTo(c.x, c.y + r)
        lineTo(c.x - r, c.y)
        close()
    }

/**
 * Un fil : planté dans la barre, il monte jusqu'à son bout ; chaque place libre est marquée d'un
 * petit point, si bien que la longueur du fil se lit sans compter. [dx] le décale (sursaut).
 */
fun DrawScope.drawThread(
    g: BoardGeometry,
    strand: Int,
    capacity: Int,
    filled: Int,
    dx: Float,
    color: Color = PerleColors.Thread,
) {
    val x = g.strandX(strand) + dx
    drawLine(color, Offset(x, g.barY(strand)), Offset(x, g.threadTop(strand)), g.bead * THREAD_W, cap = StrokeCap.Round)
    for (i in filled until capacity) {
        val p = g.bead(strand, i)
        drawCircle(PerleColors.SandLine, g.bead * SLOT_R, Offset(p.x + dx, p.y))
    }
}

/**
 * Colonne d'un fil mise en valeur : halo doré pour une cible ou un conseil ([color]), rouge pour un
 * refus. [strength] (0..1) règle l'intensité.
 */
fun DrawScope.drawColumnGlow(
    g: BoardGeometry,
    strand: Int,
    color: Color,
    strength: Float,
) {
    if (strength <= 0f) return
    val w = g.bead * COLUMN_W
    val top = g.threadTop(strand) - g.bead * COLUMN_OVER
    val bottom = g.barY(strand)
    drawRoundRect(
        color.copy(alpha = color.alpha * strength * COLUMN_ALPHA),
        Offset(g.strandX(strand) - w / 2, top),
        Size(w, bottom - top),
        CornerRadius(w / 2),
    )
    drawRoundRect(
        color.copy(alpha = color.alpha * strength),
        Offset(g.strandX(strand) - w / 2, top),
        Size(w, bottom - top),
        CornerRadius(w / 2),
        style = Stroke(g.bead * COLUMN_STROKE),
    )
}

/**
 * Fermoir doré d'un collier fini, au bout du fil. [progress] (0..1) le fait éclore : il grossit,
 * dépasse un peu sa taille et se pose.
 */
fun DrawScope.drawGoldClasp(
    center: Offset,
    size: Float,
    progress: Float,
) {
    if (progress <= 0f) return
    val pop = if (progress < POP_AT) progress / POP_AT * POP_MAX else POP_MAX - (POP_MAX - 1f) * (progress - POP_AT) / (1f - POP_AT)
    scale(pop, pop, center) {
        drawCircle(PerleColors.Shadow, size * CLASP_R, center + Offset(0f, size * CLASP_SHADOW))
        drawCircle(PerleColors.SunDeep, size * CLASP_R, center)
        drawCircle(PerleColors.Sun, size * CLASP_R * CLASP_FACE, center)
        drawCircle(PerleColors.SunLight, size * CLASP_GLINT, center + Offset(-size * CLASP_GLINT_D, -size * CLASP_GLINT_D))
        // Coche gravée : « fini ».
        val tick =
            Path().apply {
                moveTo(center.x - size * TICK_A, center.y)
                lineTo(center.x - size * TICK_B, center.y + size * TICK_A)
                lineTo(center.x + size * TICK_A, center.y - size * TICK_A)
            }
        drawPath(tick, PerleColors.Ink, style = Stroke(size * TICK_W, cap = StrokeCap.Round))
    }
}

/**
 * Fermoir à symbole qui tient un fil : un anneau de laiton fermé par-dessus le bout du fil, avec la
 * perle du collier qui l'ouvrira. [opening] (0..1) le fait s'ouvrir, monter et s'effacer ; -1 = fermé.
 */
fun DrawScope.drawLockClasp(
    center: Offset,
    size: Float,
    kind: Kind,
    opening: Float,
) {
    if (opening >= 1f) return
    val t = opening.coerceAtLeast(0f)
    val alpha = 1f - t
    val c = Offset(center.x, center.y - size * LOCK_RISE * t)
    val ring = size * LOCK_RING
    // Anse : un arc qui se soulève en s'ouvrant.
    drawArc(
        PerleColors.WoodDark.copy(alpha = alpha),
        startAngle = ARC_START - ARC_OPEN * t,
        sweepAngle = ARC_SWEEP,
        useCenter = false,
        topLeft = Offset(c.x - ring * LOCK_SHACKLE, c.y - ring * (1f + LOCK_SHACKLE)),
        size = Size(ring * 2 * LOCK_SHACKLE, ring * 2 * LOCK_SHACKLE),
        style = Stroke(size * LOCK_STROKE, cap = StrokeCap.Round),
    )
    drawCircle(PerleColors.Shadow.copy(alpha = PerleColors.Shadow.alpha * alpha), ring, c + Offset(0f, size * CLASP_SHADOW))
    drawCircle(PerleColors.WoodDark.copy(alpha = alpha), ring, c)
    drawCircle(PerleColors.Paper.copy(alpha = alpha), ring * LOCK_FACE, c)
    drawBeadMark(
        kind,
        c,
        ring * LOCK_MARK,
        color = kind.colors.main.copy(alpha = alpha),
        outline = kind.colors.dark.copy(alpha = alpha),
    )
}

private const val CLOTH_PAD = 0.12f
private const val CLOTH_CORNER = 0.5f
private const val MOTIF_STEP = 0.9f
private const val MOTIF_RATIO = 0.8f
private const val MOTIF_SIZE = 0.1f
private const val BAR_HEIGHT = 0.42f
private const val BAR_SHADOW = 0.3f
private const val BAR_FACE = 0.68f
private const val BAR_GLINT = 0.22f
private const val BAR_GLINT_W = 0.1f
private const val THREAD_W = 0.07f
private const val SLOT_R = 0.07f
private const val COLUMN_W = 1.25f
private const val COLUMN_OVER = 0.45f
private const val COLUMN_ALPHA = 0.22f
private const val COLUMN_STROKE = 0.07f
private const val POP_AT = 0.6f
private const val POP_MAX = 1.18f
private const val CLASP_R = 0.36f
private const val CLASP_FACE = 0.8f
private const val CLASP_SHADOW = 0.05f
private const val CLASP_GLINT = 0.07f
private const val CLASP_GLINT_D = 0.12f
private const val TICK_A = 0.14f
private const val TICK_B = 0.04f
private const val TICK_W = 0.07f
private const val LOCK_RISE = 0.6f
private const val LOCK_RING = 0.4f
private const val LOCK_SHACKLE = 0.62f
private const val LOCK_STROKE = 0.09f
private const val LOCK_FACE = 0.8f
private const val LOCK_MARK = 1.1f
private const val ARC_START = 180f
private const val ARC_SWEEP = 180f
private const val ARC_OPEN = 40f
