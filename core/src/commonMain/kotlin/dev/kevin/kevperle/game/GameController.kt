package dev.kevin.kevperle.game

import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.campaign.Daily
import dev.kevin.kevperle.domain.campaign.Feature
import dev.kevin.kevperle.domain.campaign.Lesson
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.LossReason
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.MoveResult
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.model.Status
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.session.GameSession
import dev.kevin.kevperle.domain.session.Hint
import dev.kevin.kevperle.domain.session.Hints
import dev.kevin.kevperle.domain.session.SavedRun
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kevperle.domain.solver.Verdict
import dev.kevin.kevperle.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevperle.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevperle.domain.usecase.RecordWinUseCase
import dev.kevin.kevperle.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevperle.domain.usecase.SaveRunUseCase
import dev.kevin.kevperle.scene.BoardScene
import dev.kevin.kevperle.scene.Cue
import dev.kevin.kevperle.scene.CueKind
import dev.kevin.kevperle.scene.Timing
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ce dont une partie a besoin, fourni par l'appli. */
class GameDeps(
    val observeProgress: ObserveProgressUseCase,
    val saveRun: SaveRunUseCase,
    val saveDailyRun: SaveDailyRunUseCase,
    val recordWin: RecordWinUseCase,
    val recordDailyWin: RecordDailyWinUseCase,
    val feedback: BoardFeedback,
    val timing: Timing,
    /** Horloge monotone en millisecondes, partagée avec l'écran qui dessine la scène. */
    val clock: () -> Long,
    /** Fil de calcul du solveur (indices, impasses). */
    val solver: CoroutineDispatcher,
    /** Le niveau d'un mode de jeu (campagne ou collier du jour ; remplaçable dans les tests). */
    val levels: (GameMode) -> Level = ::standardLevel,
)

/** Le niveau d'un mode de jeu : campagne figée ou collier du jour. */
fun standardLevel(mode: GameMode): Level =
    when (mode) {
        is GameMode.Route -> Campaign.level(mode.number)
        is GameMode.Daily -> Daily.level(mode.day)
    }

/**
 * Le déroulé d'une partie, en Kotlin pur. Le geste est « toucher un fil, puis un autre » : le premier
 * toucher lève la perle du bout et éclaire les fils qui peuvent la recevoir, le second la pose (ou dit
 * pourquoi c'est impossible). Il programme la scène et les sons, sauvegarde à chaque coup, signale les
 * impasses et présente victoire ou échec une fois les animations finies.
 */
class GameController(
    val mode: GameMode,
    private val deps: GameDeps,
    private val scope: CoroutineScope,
) {
    val level: Level
    private val session: GameSession
    val scene: BoardScene
    private val mutable: MutableStateFlow<GameUiState>
    private var refusedStamp = 0
    private var outcome: Job? = null
    private var analysis: Job? = null
    private var sounds: Job? = null

    val state: StateFlow<GameUiState>

    init {
        val progress = deps.observeProgress().value
        level = deps.levels(mode)
        val saved =
            when (mode) {
                is GameMode.Route -> progress.run.takeIf { mode.number == progress.level }
                is GameMode.Daily -> progress.daily.run.takeIf { progress.daily.runDay == mode.day }
            }
        session = GameSession(level, saved ?: SavedRun())
        scene = BoardScene(level, deps.timing).also { it.reset(session.state) }
        mutable = MutableStateFlow(snapshot(GameUiState(mode, session.state)))
        state = mutable.asStateFlow()
        if (session.state.status == Status.LOST) mutable.update { it.copy(overlay = lostOverlay()) }
        analyse()
    }

    fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.StrandTapped -> tap(event.strand)
            GameEvent.UndoClicked -> undo()
            GameEvent.HintClicked -> hint()
            GameEvent.RestartClicked -> restart()
            GameEvent.PauseClicked -> if (state.value.overlay == Overlay.None) mutable.update { it.copy(overlay = Overlay.Pause) }
            GameEvent.ResumeClicked -> if (state.value.overlay == Overlay.Pause) mutable.update { it.copy(overlay = Overlay.None) }
            GameEvent.HintDismissed -> mutable.update { it.copy(hint = null) }
            GameEvent.NextClicked, GameEvent.HomeClicked -> Unit
        }
    }

    private fun tap(strand: Int) {
        if (state.value.overlay != Overlay.None || session.state.status != Status.PLAYING) return
        if (strand !in level.strands.indices) return
        val selected = state.value.selected
        when (selected) {
            null -> pick(strand)
            strand -> {
                scene.deselect(deps.clock())
                mutable.update { it.copy(selected = null, targets = emptyList()) }
            }
            else -> drop(Move(selected, strand))
        }
    }

    /** Premier toucher : la perle du bout se lève, et les fils qui peuvent la recevoir s'éclairent. */
    private fun pick(strand: Int) {
        val refusal = Rules.giveRefusal(session.state, strand)
        if (refusal != null) {
            refuse(strand, refusal)
            return
        }
        scene.select(strand, deps.clock())
        deps.feedback.lift()
        mutable.update { it.copy(selected = strand, targets = Rules.targets(session.state, strand), refused = null) }
    }

    /** Second toucher : la perle part vers l'autre fil, ou retombe et le refus s'explique. */
    private fun drop(move: Move) {
        when (val result = session.play(move)) {
            is MoveResult.Moved -> {
                play(scene.apply(result.events, deps.clock()))
                save()
                mutable.update { snapshot(it).copy(hint = null, refused = null, deadEnd = false) }
                when (result.state.status) {
                    Status.WON -> won()
                    Status.LOST -> lost()
                    Status.PLAYING -> analyse()
                }
            }
            is MoveResult.Refused -> {
                scene.deselect(deps.clock())
                mutable.update { it.copy(selected = null, targets = emptyList()) }
                refuse(result.strand, result.reason)
            }
            MoveResult.Ignored -> Unit
        }
    }

    private fun refuse(
        strand: Int,
        reason: Refusal,
    ) {
        scene.bump(strand, deps.clock())
        deps.feedback.refused()
        mutable.update { it.copy(refused = RefusedTap(strand, reason, ++refusedStamp)) }
    }

    private fun undo() {
        if (!session.undo()) return
        outcome?.cancel()
        sounds?.cancel()
        scene.reset(session.state)
        deps.feedback.undo()
        save()
        mutable.update { snapshot(it).copy(overlay = Overlay.None, hint = null, refused = null, deadEnd = false) }
        analyse()
    }

    private fun restart() {
        outcome?.cancel()
        sounds?.cancel()
        session.restart()
        scene.reset(session.state)
        save()
        mutable.update { snapshot(it).copy(overlay = Overlay.None, hint = null, refused = null, deadEnd = false) }
        analyse()
    }

    /** L'indice montre un coup et dit pourquoi ; la perle levée se repose pour suivre la main. */
    private fun hint() {
        if (state.value.overlay != Overlay.None || session.state.status != Status.PLAYING) return
        deps.feedback.hint()
        session.useHint()
        save()
        scene.deselect(deps.clock())
        mutable.update { it.copy(selected = null, targets = emptyList(), refused = null) }
        val current = session.state
        scope.launch {
            val hint = withContext(deps.solver) { Hints.hintFor(current) }
            if (session.state !== current) return@launch
            mutable.update { it.copy(hint = hint, deadEnd = it.deadEnd || hint == Hint.Undo) }
        }
    }

    /**
     * Cherche en arrière-plan si la position reste gagnable, et quel coup montrer pendant le tutoriel.
     * Une impasse prouvée s'annonce comme un échec : court, expliqué, réparable d'un toucher.
     */
    private fun analyse() {
        analysis?.cancel()
        if (session.state.status != Status.PLAYING) return
        val current = session.state
        val teaching = lesson() in TEACHING
        analysis =
            scope.launch {
                val solution = withContext(deps.solver) { Solver.solve(current, ANALYSIS_BUDGET) }
                if (session.state !== current) return@launch
                val dead = solution.verdict == Verdict.DEAD
                mutable.update { it.copy(deadEnd = dead, pointAt = if (teaching) solution.moves.firstOrNull() else null) }
                if (dead) conclude(Overlay.Lost(LossReason.DEAD_END)) { deps.feedback.lose() }
            }
    }

    private fun won() {
        val stars = session.stars()
        val moves = session.moves.size
        val overlay =
            when (mode) {
                is GameMode.Route -> {
                    deps.recordWin(mode.number, stars)
                    val inCampaign = mode.number <= Campaign.LEVELS
                    Overlay.Won(
                        stars = stars,
                        title = (mode.number * TITLE_STEP + stars) % VICTORY_TITLES,
                        moves = moves,
                        toChest = if (inCampaign) Campaign.toNextChest(mode.number) % Campaign.STAGE else 0,
                        chest = if (inCampaign && mode.number % Campaign.STAGE == 0) mode.number / Campaign.STAGE - 1 else -1,
                        unlocks = Campaign.unlockedAt(mode.number + 1),
                        streak = 0,
                    )
                }
                is GameMode.Daily -> {
                    deps.recordDailyWin(mode.day)
                    val streak =
                        deps
                            .observeProgress()
                            .value.daily.streak
                    Overlay.Won(stars, ((mode.day % VICTORY_TITLES).toInt() + stars) % VICTORY_TITLES, moves, 0, -1, null, streak)
                }
            }
        conclude(overlay) { deps.feedback.win() }
    }

    private fun lost() = conclude(lostOverlay()) { deps.feedback.lose() }

    private fun lostOverlay(): Overlay = Overlay.Lost(session.state.loss ?: LossReason.STUCK)

    /** Présente l'issue une fois les animations du dernier coup terminées. */
    private fun conclude(
        overlay: Overlay,
        cue: () -> Unit,
    ) {
        outcome?.cancel()
        outcome =
            scope.launch {
                // Victoire : on savoure la grille résolue un instant avant que la fenêtre ne la recouvre.
                delay((scene.settleAt - deps.clock()).coerceAtLeast(0) + if (overlay is Overlay.Won) deps.timing.solvedHoldMs else 0L)
                cue()
                mutable.update { it.copy(overlay = overlay) }
            }
    }

    private fun play(cues: List<Cue>) {
        if (cues.isEmpty()) return
        sounds =
            scope.launch {
                for (cue in cues) {
                    delay((cue.at - deps.clock()).coerceAtLeast(0).coerceAtMost(MAX_CUE_DELAY))
                    when (cue.kind) {
                        CueKind.LAND -> deps.feedback.land(cue.step)
                        CueKind.CLOSE -> deps.feedback.close()
                        CueKind.UNLOCK -> deps.feedback.unlock()
                    }
                }
            }
    }

    private fun save() {
        val run = session.snapshot().takeIf { session.state.status != Status.WON }
        when (mode) {
            is GameMode.Route -> deps.saveRun(run)
            is GameMode.Daily -> deps.saveDailyRun(mode.day, run)
        }
    }

    private fun lesson(): Lesson? = (mode as? GameMode.Route)?.let { Campaign.lesson(it.number) }

    private fun upcoming(): Feature? {
        val number = (mode as? GameMode.Route)?.number ?: return null
        return Feature.entries.firstOrNull { it.level > number }
    }

    private fun snapshot(previous: GameUiState): GameUiState =
        previous.copy(
            game = session.state,
            selected = null,
            targets = emptyList(),
            canUndo = session.canUndo,
            moves = session.moves.size,
            lesson = lesson(),
            upcoming = upcoming(),
            pointAt = null,
        )

    companion object {
        /** Nombre de titres de victoire différents. */
        const val VICTORY_TITLES = 8
        private const val TITLE_STEP = 3
        private const val ANALYSIS_BUDGET = 20_000
        private const val MAX_CUE_DELAY = 5_000L

        /** Leçons pendant lesquelles la main montre le coup à jouer. */
        private val TEACHING = setOf(Lesson.TAP, Lesson.MATCH, Lesson.EMPTY)
    }
}
