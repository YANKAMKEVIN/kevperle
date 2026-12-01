package dev.kevin.kevperle.domain.campaign

import dev.kevin.kevperle.domain.generator.GenParams
import dev.kevin.kevperle.domain.generator.LevelGenerator
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Strand
import dev.kevin.kit.random.Mulberry32

/** Une nouveauté de l'atelier, annoncée à l'avance puis débloquée à son niveau. */
enum class Feature(
    val level: Int,
) {
    LENGTHS(11),
    HIDDEN(21),
    CLASPS(31),
}

/** Ce que le premier passage d'un niveau apprend au joueur (une règle à la fois, par l'action). */
enum class Lesson { TAP, MATCH, EMPTY, UNDO, LENGTHS, HIDDEN, CLASPS }

/**
 * La campagne : 60 niveaux en 6 mondes de 10. Les quatre premiers sont faits main (ils apprennent les
 * règles), les autres sont générés puis figés : chaque graine a été choisie par `outils/ChoisirGraines`
 * pour suivre la courbe de difficulté, et les tests vérifient qu'ils restent gagnables. Après le
 * niveau 60, la campagne continue sans fin avec des niveaux générés : pas de mur.
 */
object Campaign {
    const val LEVELS = 60
    const val STAGE = 10
    const val STAGES = LEVELS / STAGE

    fun level(number: Int): Level {
        require(number >= 1) { "Les niveaux commencent à 1" }
        Handmade.LEVELS.getOrNull(number - 1)?.let { return it }
        if (number <= LEVELS) {
            // Niveau figé : le tirage de sa graine, vérifié gagnable par les tests.
            return LevelGenerator.deal(params(number), Mulberry32(seed(number))) ?: error("Graine $number invalide")
        }
        return LevelGenerator.generate(params(number), seed(number))
    }

    fun lesson(number: Int): Lesson? =
        if (number <= Handmade.LEVELS.size) {
            Lesson.entries[number - 1]
        } else {
            when (unlockedAt(number)) {
                Feature.LENGTHS -> Lesson.LENGTHS
                Feature.HIDDEN -> Lesson.HIDDEN
                Feature.CLASPS -> Lesson.CLASPS
                null -> null
            }
        }

    /** Monde (0..5) du niveau ; au-delà de la campagne, le dernier. */
    fun stage(number: Int): Int = ((number - 1) / STAGE).coerceIn(0, STAGES - 1)

    /** Niveaux corsés : le 5e et le 10e de chaque monde. */
    fun isHard(number: Int): Boolean = number > STAGE / 2 && number % (STAGE / 2) == 0

    /** Nouveauté qui apparaît exactement à ce niveau. */
    fun unlockedAt(number: Int): Feature? = Feature.entries.firstOrNull { it.level == number }

    /** Niveaux qu'il reste à gagner avant le prochain coffre, une fois [won] niveaux gagnés (1..10). */
    fun toNextChest(won: Int): Int = STAGE - won % STAGE

    /** Coffres ouverts après [won] niveaux gagnés. */
    fun chests(won: Int): Int = (won / STAGE).coerceAtMost(STAGES)

    fun seed(number: Int): Long = if (number <= LEVELS) SEEDS[number - 1] else ENDLESS_SEED + number

    /**
     * Paramètres du générateur : une sorte de plus à mi-monde, une nouveauté par monde, et un coup de
     * collier sur les niveaux corsés.
     */
    fun params(number: Int): GenParams {
        val stage = stage(number)
        val step = if (number > LEVELS) STAGE - 1 else (number - 1) % STAGE
        val hard = isHard(number) || number > LEVELS
        val base = STAGE_PARAMS[stage]
        val kinds = (base.kinds + step / HALF + if (hard) 1 else 0).coerceAtMost(Kind.entries.size)
        return base.copy(kinds = kinds, minMoves = kinds * MOVES_PER_KIND + step / 2 + if (hard) HARD_BONUS else 0)
    }

    /** Fourchette de longueur de solution visée pour un niveau figé (sert au choix des graines). */
    fun target(number: Int): IntRange = params(number).minMoves.let { it..it + TARGET_SPAN }

    private const val HALF = 5
    private const val MOVES_PER_KIND = 3
    private const val HARD_BONUS = 4
    private const val TARGET_SPAN = 12
    private const val ENDLESS_SEED = 7_000L

    private val STAGE_PARAMS =
        listOf(
            GenParams(kinds = 3),
            GenParams(kinds = 3, lengths = true),
            GenParams(kinds = 4, lengths = true, hidden = true),
            GenParams(kinds = 4, lengths = true, locks = 1),
            GenParams(kinds = 5, lengths = true, hidden = true, locks = 1),
            GenParams(kinds = 5, lengths = true, hidden = true, locks = 2),
        )

    /** Graines retenues par `outils/ChoisirGraines` (une par niveau, les quatre premières inutilisées). */
    private val SEEDS: LongArray =
        longArrayOf(
            0,
            0,
            0,
            0,
            5003,
            6000,
            7000,
            8004,
            9007,
            36658,
            11000,
            12000,
            13002,
            14000,
            15000,
            16000,
            17000,
            18000,
            19000,
            20000,
            21001,
            22001,
            23001,
            24003,
            25000,
            26000,
            27001,
            28000,
            29000,
            30003,
            31000,
            32000,
            33001,
            34001,
            35002,
            36021,
            37002,
            38000,
            39007,
            40002,
            41005,
            42001,
            43007,
            44002,
            45004,
            46001,
            47006,
            48013,
            49013,
            50000,
            51004,
            52035,
            53033,
            54061,
            55034,
            56078,
            57042,
            58013,
            59005,
            60061,
        )
}

/** Les quatre niveaux faits main : un geste, la même sorte, le fil vide, puis le droit à l'erreur. */
internal object Handmade {
    private val A = Kind.CORAIL
    private val B = Kind.INDIGO
    private val C = Kind.SAFRAN

    val LEVELS: List<Level> =
        listOf(
            Level(listOf(Strand(4, listOf(A, A, A)), Strand(4, listOf(A)))),
            Level(listOf(Strand(3, listOf(A, A, B)), Strand(3, listOf(B, B)), Strand(3, listOf(A)))),
            Level(listOf(Strand(3, listOf(A, B, A)), Strand(3, listOf(B, A, B)), Strand(3))),
            Level(
                listOf(
                    Strand(4, listOf(A, B, C, A)),
                    Strand(4, listOf(B, C, A, B)),
                    Strand(4, listOf(C, A, B, C)),
                    Strand(4),
                    Strand(4),
                ),
            ),
        )
}
