package dev.kevin.kevperle.game

import dev.kevin.kevperle.DEAD_TRAP
import dev.kevin.kevperle.FakeProgressRepository
import dev.kevin.kevperle.domain.campaign.Daily
import dev.kevin.kevperle.domain.campaign.Feature
import dev.kevin.kevperle.domain.campaign.Lesson
import dev.kevin.kevperle.domain.model.DailyProgress
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.LossReason
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.Progress
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.session.Hint
import dev.kevin.kevperle.domain.session.SavedRun
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevperle.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevperle.domain.usecase.RecordWinUseCase
import dev.kevin.kevperle.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevperle.domain.usecase.SaveRunUseCase
import dev.kevin.kevperle.scene.Timing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Enregistre les sons demandés, dans l'ordre. */
internal class RecordingFeedback : BoardFeedback {
    val log = ArrayList<String>()

    override fun lift() = log.add("lift").let { }

    override fun land(step: Int) = log.add("land$step").let { }

    override fun close() = log.add("close").let { }

    override fun unlock() = log.add("unlock").let { }

    override fun refused() = log.add("refused").let { }

    override fun undo() = log.add("undo").let { }

    override fun hint() = log.add("hint").let { }

    override fun win() = log.add("win").let { }

    override fun lose() = log.add("lose").let { }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameControllerTest {
    private val feedback = RecordingFeedback()

    private fun TestScope.controller(
        mode: GameMode,
        repo: FakeProgressRepository = FakeProgressRepository(),
        timing: Timing = Timing.INSTANT,
        level: Level? = null,
    ): GameController {
        val deps =
            GameDeps(
                ObserveProgressUseCase(repo),
                SaveRunUseCase(repo),
                SaveDailyRunUseCase(repo),
                RecordWinUseCase(repo),
                RecordDailyWinUseCase(repo),
                feedback,
                timing,
                clock = { currentTime },
                solver = StandardTestDispatcher(testScheduler),
                levels = if (level == null) ::standardLevel else { _ -> level },
            )
        return GameController(mode, deps, backgroundScope).also { settle() }
    }

    /** Laisse passer assez de temps pour toutes les animations et recherches (y compris en tâche de fond). */
    private fun TestScope.settle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    /** Touche les fils dans l'ordre (deux touchers par coup). */
    private fun TestScope.tap(
        c: GameController,
        vararg strands: Int,
    ) {
        strands.forEach { c.onEvent(GameEvent.StrandTapped(it)) }
        settle()
    }

    private fun TestScope.play(
        c: GameController,
        moves: List<Move>,
    ) = tap(c, *moves.flatMap { listOf(it.from, it.to) }.toIntArray())

    @Test
    fun `le premier niveau montre le geste et se gagne en un geste`() =
        runTest {
            val repo = FakeProgressRepository()
            val c = controller(GameMode.Route(1), repo)
            assertEquals(Lesson.TAP, c.state.value.lesson)
            assertEquals(Move(1, 0), c.state.value.pointAt)
            assertEquals(1, c.state.value.guide)
            assertEquals(Feature.LENGTHS, c.state.value.upcoming)
            tap(c, 1)
            // La perle est levée : les fils qui peuvent la recevoir s'éclairent, la main passe à l'arrivée.
            assertEquals(1, c.state.value.selected)
            assertEquals(listOf(0), c.state.value.targets)
            assertEquals(0, c.state.value.guide)
            tap(c, 0)
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(3, won.stars)
            assertEquals(1, won.moves)
            assertEquals(9, won.toChest)
            assertEquals(-1, won.chest)
            assertEquals(2, repo.progress.value.level)
            assertNull(repo.progress.value.run)
            assertEquals(listOf("lift", "land3", "close", "win"), feedback.log)
        }

    @Test
    fun `toucher deux fois le meme fil repose la perle`() =
        runTest {
            val c = controller(GameMode.Route(1))
            tap(c, 0, 0)
            assertNull(c.state.value.selected)
            assertEquals(emptyList(), c.state.value.targets)
            assertEquals(0, c.state.value.moves)
            assertEquals(listOf("lift"), feedback.log)
        }

    @Test
    fun `un geste refuse dit pourquoi et rien ne change`() =
        runTest {
            val c = controller(GameMode.Route(2))
            assertEquals(Lesson.MATCH, c.state.value.lesson)
            // Corail sur indigo : refusé.
            tap(c, 2, 1)
            assertEquals(RefusedTap(1, Refusal.MISMATCH, 1), c.state.value.refused)
            assertNull(c.state.value.selected)
            assertFalse(c.state.value.canUndo)
            assertEquals(listOf("lift", "refused"), feedback.log)
            c.onEvent(GameEvent.StrandTapped(99))
            assertEquals(
                1,
                c.state.value.refused
                    ?.stamp,
            )
            tap(c, 0, 1)
            assertNull(c.state.value.refused)
            assertEquals(1, c.state.value.moves)
            // Le collier indigo est fini : on ne le reprend plus.
            tap(c, 1)
            assertEquals(RefusedTap(1, Refusal.CLOSED, 2), c.state.value.refused)
            assertNull(c.state.value.selected)
        }

    @Test
    fun `chaque coup est sauvegarde et la partie reprend`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3)))
            val c = controller(GameMode.Route(3), repo)
            tap(c, 0, 2)
            assertEquals(SavedRun(listOf(Move(0, 2))), repo.progress.value.run)
            val again = controller(GameMode.Route(3), repo)
            assertEquals(1, again.state.value.moves)
            assertTrue(again.state.value.canUndo)
            assertEquals(
                1,
                again.state.value.game.piles[2]
                    .size,
            )
        }

    @Test
    fun `la partie en cours d'un autre niveau n'est pas reprise`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3), run = SavedRun(listOf(Move(0, 2)))))
            val c = controller(GameMode.Route(2), repo)
            assertEquals(0, c.state.value.moves)
        }

    @Test
    fun `le piege bloque tout puis s'annule gratuitement`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 4, stars = listOf(3, 3, 3)))
            val c = controller(GameMode.Route(4), repo)
            assertEquals(Lesson.UNDO, c.state.value.lesson)
            assertNull(c.state.value.pointAt)
            tap(c, 0, 2)
            assertEquals(Overlay.Lost(LossReason.STUCK), c.state.value.overlay)
            assertEquals("lose", feedback.log.last())
            // Les touchers sous la fenêtre sont ignorés.
            tap(c, 1)
            assertNull(c.state.value.selected)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertEquals(Status.PLAYING, c.state.value.game.status)
            // Plus aucun coup joué : rien à reprendre, mais l'annulation compte pour les étoiles.
            assertNull(repo.progress.value.run)
            tap(c, 1, 2, 1, 2, 0, 1)
            assertEquals(2, assertIs<Overlay.Won>(c.state.value.overlay).stars)
        }

    @Test
    fun `une partie perdue sauvegardee se rouvre sur l'echec`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 4, stars = listOf(3, 3, 3), run = SavedRun(listOf(Move(0, 2)))))
            val c = controller(GameMode.Route(4), repo)
            assertEquals(Overlay.Lost(LossReason.STUCK), c.state.value.overlay)
            c.onEvent(GameEvent.RestartClicked)
            assertEquals(Overlay.None, c.state.value.overlay)
            assertFalse(c.state.value.canUndo)
            assertNull(repo.progress.value.run)
        }

    @Test
    fun `une impasse prouvee s'annonce comme un echec`() =
        runTest {
            val c = controller(GameMode.Route(7), level = DEAD_TRAP)
            tap(c, 0, 2)
            assertEquals(Status.PLAYING, c.state.value.game.status)
            assertTrue(c.state.value.deadEnd)
            assertEquals(Overlay.Lost(LossReason.DEAD_END), c.state.value.overlay)
            assertEquals("lose", feedback.log.last())
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertFalse(c.state.value.deadEnd)
        }

    @Test
    fun `l'indice montre un coup et dit pourquoi - et coute une etoile`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 4, stars = listOf(3, 3, 3)))
            val c = controller(GameMode.Route(4), repo)
            tap(c, 1, 2, 0)
            c.onEvent(GameEvent.HintClicked)
            assertNull(c.state.value.selected)
            settle()
            val hint = assertIs<Hint.Play>(c.state.value.hint)
            assertTrue(Rules.canMove(c.state.value.game, hint.move))
            assertEquals(hint.move.from, c.state.value.guide)
            assertEquals(
                1,
                repo.progress.value.run
                    ?.hints,
            )
            c.onEvent(GameEvent.HintDismissed)
            assertNull(c.state.value.hint)
            play(c, Solver.solve(c.state.value.game).moves)
            assertEquals(1, assertIs<Overlay.Won>(c.state.value.overlay).stars)
            assertEquals(listOf(3, 3, 3, 1), repo.progress.value.stars)
        }

    @Test
    fun `la pause s'ouvre et se referme sans toucher au plateau`() =
        runTest {
            val c = controller(GameMode.Route(2))
            c.onEvent(GameEvent.PauseClicked)
            assertEquals(Overlay.Pause, c.state.value.overlay)
            tap(c, 0)
            assertNull(c.state.value.selected)
            c.onEvent(GameEvent.HintClicked)
            settle()
            assertNull(c.state.value.hint)
            c.onEvent(GameEvent.ResumeClicked)
            assertEquals(Overlay.None, c.state.value.overlay)
            c.onEvent(GameEvent.ResumeClicked)
            c.onEvent(GameEvent.NextClicked)
            c.onEvent(GameEvent.HomeClicked)
            assertEquals(Overlay.None, c.state.value.overlay)
        }

    @Test
    fun `le dixieme niveau ouvre le coffre et annonce la nouveaute`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 10, stars = List(9) { 3 }))
            val c = controller(GameMode.Route(10), repo)
            assertNull(c.state.value.lesson)
            play(c, Solver.solve(c.state.value.game).moves)
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(0, won.chest)
            assertEquals(0, won.toChest)
            assertEquals(Feature.LENGTHS, won.unlocks)
            assertEquals(11, repo.progress.value.level)
        }

    @Test
    fun `apres la campagne il n'y a plus de coffre ni de nouveaute`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 70, stars = List(69) { 1 }))
            val c = controller(GameMode.Route(70), repo)
            assertNull(c.state.value.upcoming)
            play(c, Solver.solve(c.state.value.game).moves)
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(-1, won.chest)
            assertEquals(0, won.toChest)
        }

    @Test
    fun `le collier du jour garde sa partie et fait avancer la serie`() =
        runTest {
            val day = 20_800L
            val repo = FakeProgressRepository(Progress(daily = DailyProgress(lastWin = day - 1, streak = 2, bestStreak = 2)))
            val c = controller(GameMode.Daily(day), repo)
            assertNull(c.state.value.lesson)
            assertNull(c.state.value.upcoming)
            val moves = Solver.solve(Rules.initial(Daily.level(day))).moves
            play(c, moves.take(1))
            assertEquals(day, repo.progress.value.daily.runDay)
            assertEquals(SavedRun(moves.take(1)), repo.progress.value.daily.run)
            val again = controller(GameMode.Daily(day), repo)
            assertTrue(again.state.value.canUndo)
            play(again, moves.drop(1))
            val won = assertIs<Overlay.Won>(again.state.value.overlay)
            assertEquals(3, won.streak)
            assertEquals(moves.size, won.moves)
            assertEquals(3, repo.progress.value.daily.streak)
            assertNull(repo.progress.value.daily.run)
            assertEquals(1, repo.progress.value.level)
            // La partie d'hier n'est pas reprise aujourd'hui.
            val stale = FakeProgressRepository(Progress(daily = DailyProgress(runDay = day - 1, run = SavedRun(moves.take(1)))))
            assertFalse(controller(GameMode.Daily(day), stale).state.value.canUndo)
        }

    @Test
    fun `la victoire attend la fin des animations et les sons suivent la scene`() =
        runTest {
            val timing = Timing()
            val c = controller(GameMode.Route(1), timing = timing)
            c.onEvent(GameEvent.StrandTapped(1))
            c.onEvent(GameEvent.StrandTapped(0))
            advanceTimeBy(timing.flyMs / 2)
            assertEquals(Status.WON, c.state.value.game.status)
            assertEquals(Overlay.None, c.state.value.overlay)
            assertEquals(listOf("lift"), feedback.log)
            assertTrue(c.scene.animating(currentTime))
            advanceTimeBy(c.scene.settleAt - currentTime)
            // Animations finies : la grille résolue reste seule à l'écran un moment.
            advanceTimeBy(timing.solvedHoldMs - 1)
            assertEquals(Overlay.None, c.state.value.overlay)
            assertEquals(listOf("lift", "land3", "close"), feedback.log)
            advanceTimeBy(2)
            runCurrent()
            assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals("win", feedback.log.last())
        }

    @Test
    fun `annuler pendant l'animation d'un echec annule aussi la fenetre`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 4, stars = listOf(3, 3, 3)))
            val c = controller(GameMode.Route(4), repo, Timing())
            c.onEvent(GameEvent.StrandTapped(0))
            c.onEvent(GameEvent.StrandTapped(2))
            advanceTimeBy(50)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertFalse("lose" in feedback.log)
            assertEquals("undo", feedback.log.last())
        }

    @Test
    fun `le fermoir s'ouvre en musique`() =
        runTest {
            val c = controller(GameMode.Route(31))
            assertEquals(Lesson.CLASPS, c.state.value.lesson)
            assertTrue(c.state.value.game.level.hasLocks)
            play(c, Solver.solve(c.state.value.game).moves)
            assertIs<Overlay.Won>(c.state.value.overlay)
            assertTrue("unlock" in feedback.log)
            assertEquals(c.level.kinds.size, feedback.log.count { it == "close" })
        }
}
