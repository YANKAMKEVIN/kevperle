package dev.kevin.kevperle.palette

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/** Regards simulés (Machado, 2009) : la palette doit tenir pour chacun. */
enum class Vision(
    val matrix: List<Double>,
) {
    NORMAL(listOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)),
    PROTAN(listOf(0.152286, 1.052583, -0.204868, 0.114503, 0.786281, 0.099216, -0.003882, -0.048116, 1.051998)),
    DEUTAN(listOf(0.367322, 0.860646, -0.227968, 0.280085, 0.672501, 0.047413, -0.011820, 0.042940, 0.968881)),
    TRITAN(listOf(1.255528, -0.076749, -0.178779, -0.078411, 0.930809, 0.147602, 0.004733, 0.691367, 0.303900)),
}

/** Calculs de couleur : contraste WCAG, simulation des daltonismes, écart ΔE (CIE 1976). */
object ColorMath {
    private const val SRGB_KNEE = 0.04045
    private const val SRGB_SLOPE = 12.92
    private const val SRGB_OFFSET = 0.055
    private const val SRGB_GAMMA = 2.4
    private const val LAB_KNEE = 0.008856
    private const val CHANNEL = 255.0

    private fun channel(
        argb: Long,
        shift: Int,
    ): Double {
        val c = ((argb shr shift) and 0xFF) / CHANNEL
        return if (c <= SRGB_KNEE) c / SRGB_SLOPE else ((c + SRGB_OFFSET) / (1 + SRGB_OFFSET)).pow(SRGB_GAMMA)
    }

    /** Composantes linéaires (rouge, vert, bleu) dans 0..1. */
    fun linear(argb: Long): DoubleArray = doubleArrayOf(channel(argb, 16), channel(argb, 8), channel(argb, 0))

    fun luminance(argb: Long): Double = linear(argb).let { 0.2126 * it[0] + 0.7152 * it[1] + 0.0722 * it[2] }

    /** Rapport de contraste WCAG entre deux couleurs opaques (1 à 21). */
    fun contrast(
        a: Long,
        b: Long,
    ): Double {
        val hi = maxOf(luminance(a), luminance(b))
        val lo = minOf(luminance(a), luminance(b))
        return (hi + 0.05) / (lo + 0.05)
    }

    /** La couleur telle que la voit [vision], en coordonnées Lab. */
    fun seen(
        argb: Long,
        vision: Vision,
    ): DoubleArray {
        val v = linear(argb)
        val m = vision.matrix
        val sim = DoubleArray(3) { r -> (m[r * 3] * v[0] + m[r * 3 + 1] * v[1] + m[r * 3 + 2] * v[2]).coerceIn(0.0, 1.0) }
        return lab(sim)
    }

    /** Écart perçu entre deux couleurs pour [vision]. */
    fun deltaE(
        a: Long,
        b: Long,
        vision: Vision = Vision.NORMAL,
    ): Double {
        val x = seen(a, vision)
        val y = seen(b, vision)
        return sqrt((0..2).sumOf { (x[it] - y[it]).pow(2) })
    }

    private fun lab(v: DoubleArray): DoubleArray {
        fun f(t: Double) = if (t > LAB_KNEE) cbrt(t) else 7.787 * t + 16.0 / 116
        val fx = f((0.4124 * v[0] + 0.3576 * v[1] + 0.1805 * v[2]) / 0.95047)
        val fy = f(0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2])
        val fz = f((0.0193 * v[0] + 0.1192 * v[1] + 0.9505 * v[2]) / 1.08883)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }
}
