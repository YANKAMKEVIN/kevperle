package dev.kevin.kevperle.domain

import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.campaign.Daily
import dev.kevin.kevperle.domain.campaign.Feature
import dev.kevin.kevperle.domain.campaign.Lesson
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kevperle.play
import dev.kevin.kevperle.scene.BoardGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CampaignTest {
    private val levels: List<Level> = (1..Campaign.LEVELS).map(Campaign::level)
    private val solutions = levels.map { Solver.solve(Rules.initial(it)) }

    @Test
    fun `les soixante niveaux sont coherents et gagnables`() {
        levels.forEachIndexed { i, level ->
            val number = i + 1
            assertNull(Rules.validate(level), "niveau $number")
            assertEquals(Verdict.WINNABLE, solutions[i].verdict, "niveau $number")
            assertEquals(Status.PLAYING, Rules.initial(level).status, "niveau $number")
            assertEquals(0, Rules.initial(level).necklacesDone, "niveau $number")
            // Deux rangées de cinq fils au plus : des cibles larges sur un écran de téléphone.
            assertTrue(level.size <= 2 * BoardGeometry.PER_ROW, "niveau $number")
        }
    }

    @Test
    fun `les niveaux generes sont figes et suivent la fourchette visee`() {
        for (number in 5..Campaign.LEVELS) {
            assertEquals(levels[number - 1], Campaign.level(number))
            assertTrue(solutions[number - 1].moves.size in Campaign.target(number), "niveau $number : ${solutions[number - 1].moves.size}")
            assertEquals(Campaign.params(number).kinds, levels[number - 1].kinds.size, "niveau $number")
        }
    }

    @Test
    fun `le premier niveau se gagne en un geste`() {
        val level = Campaign.level(1)
        assertEquals(Lesson.TAP, Campaign.lesson(1))
        assertEquals(listOf(Move(1, 0)), solutions[0].moves)
        assertEquals(Status.WON, Rules.initial(level).play(1 to 0).status)
    }

    @Test
    fun `le quatrieme niveau tend un piege qu'on annule`() {
        val start = Rules.initial(Campaign.level(4))
        assertEquals(Status.LOST, start.play(0 to 2).status)
        assertEquals(Verdict.WINNABLE, Solver.solve(start.play(1 to 2)).verdict)
    }

    @Test
    fun `chaque lecon arrive une fois dans l'ordre`() {
        assertEquals(listOf(Lesson.TAP, Lesson.MATCH, Lesson.EMPTY, Lesson.UNDO, null), (1..5).map(Campaign::lesson))
        assertEquals(Lesson.LENGTHS, Campaign.lesson(Feature.LENGTHS.level))
        assertEquals(Lesson.HIDDEN, Campaign.lesson(Feature.HIDDEN.level))
        assertEquals(Lesson.CLASPS, Campaign.lesson(Feature.CLASPS.level))
        assertNull(Campaign.lesson(12))
        assertEquals(Lesson.entries.size, (1..Campaign.LEVELS).mapNotNull(Campaign::lesson).distinct().size)
    }

    @Test
    fun `la difficulte monte de monde en monde`() {
        val byStage =
            (0 until Campaign.STAGES).map { stage ->
                (0 until Campaign.STAGE).map { solutions[stage * Campaign.STAGE + it].moves.size }.average()
            }
        for (i in 1 until byStage.size) assertTrue(byStage[i] > byStage[i - 1], "mondes ${i - 1} et $i : $byStage")
        val beads = (0 until Campaign.STAGES).map { s -> (0 until Campaign.STAGE).sumOf { levels[s * Campaign.STAGE + it].beadCount } }
        for (i in 1 until beads.size) assertTrue(beads[i] > beads[i - 1], "perles : $beads")
    }

    @Test
    fun `les niveaux corses sont plus longs que leur voisin`() {
        val hard = (1..Campaign.LEVELS).filter(Campaign::isHard)
        assertEquals(11, hard.size)
        for (number in hard) {
            assertTrue(solutions[number - 1].moves.size > solutions[number - 2].moves.size - 2, "niveau $number")
            assertTrue(levels[number - 1].kinds.size >= levels[number - 2].kinds.size, "niveau $number")
        }
    }

    @Test
    fun `les nouveautes apparaissent au niveau annonce`() {
        assertTrue((1 until Feature.LENGTHS.level).none { levels[it - 1].hasLengths && it > 4 })
        assertTrue((1 until Feature.HIDDEN.level).none { levels[it - 1].hidden })
        assertTrue((1 until Feature.CLASPS.level).none { levels[it - 1].hasLocks })
        assertTrue(levels[Feature.LENGTHS.level - 1].hasLengths)
        assertTrue(levels[Feature.HIDDEN.level - 1].hidden)
        assertTrue(levels[Feature.CLASPS.level - 1].hasLocks)
        assertEquals(Feature.HIDDEN, Campaign.unlockedAt(21))
        assertNull(Campaign.unlockedAt(22))
    }

    @Test
    fun `mondes coffres et niveaux corses`() {
        assertEquals(0, Campaign.stage(1))
        assertEquals(0, Campaign.stage(10))
        assertEquals(1, Campaign.stage(11))
        assertEquals(5, Campaign.stage(60))
        assertEquals(5, Campaign.stage(75))
        assertFalse(Campaign.isHard(5))
        assertTrue(Campaign.isHard(10))
        assertTrue(Campaign.isHard(15))
        assertFalse(Campaign.isHard(16))
        assertEquals(9, Campaign.toNextChest(1))
        assertEquals(1, Campaign.toNextChest(9))
        assertEquals(10, Campaign.toNextChest(10))
        assertEquals(0, Campaign.chests(9))
        assertEquals(1, Campaign.chests(10))
        assertEquals(6, Campaign.chests(200))
    }

    @Test
    fun `la campagne continue apres le dernier niveau`() {
        for (number in listOf(61, 62, 100)) {
            val level = Campaign.level(number)
            assertNull(Rules.validate(level))
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "niveau $number")
        }
        assertEquals(Campaign.level(61), Campaign.level(61))
        assertFailsWith<IllegalArgumentException> { Campaign.level(0) }
    }

    @Test
    fun `le collier du jour est le meme pour tous et gagnable chaque jour`() {
        assertEquals(Daily.level(20_800), Daily.level(20_800))
        for (day in 20_800L until 20_830L) {
            val level = Daily.level(day)
            assertNull(Rules.validate(level), "jour $day")
            assertTrue(level.hidden && level.hasLocks, "jour $day")
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "jour $day")
        }
    }

    @Test
    fun `la serie avance d'un jour sur l'autre et tombe apres un jour saute`() {
        assertEquals(1, Daily.nextStreak(100, -1, 0))
        assertEquals(4, Daily.nextStreak(100, 99, 3))
        assertEquals(3, Daily.nextStreak(100, 100, 3))
        assertEquals(1, Daily.nextStreak(100, 97, 3))
        assertEquals(3, Daily.liveStreak(100, 99, 3))
        assertEquals(3, Daily.liveStreak(100, 100, 3))
        assertEquals(0, Daily.liveStreak(101, 99, 3))
    }
}
