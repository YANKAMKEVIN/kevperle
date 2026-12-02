package dev.kevin.kevperle.scene

import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Level
import dev.kevin.kevperle.domain.model.MoveEvent

/** Durées des animations, en millisecondes. Tout à zéro en mode rapide (parcours automatisés). */
data class Timing(
    val liftMs: Long = 110,
    val flyMs: Long = 300,
    val closeMs: Long = 380,
    val unlockMs: Long = 360,
    val revealMs: Long = 260,
    val bumpMs: Long = 320,
    /** Grille résolue laissée à l'écran, animations finies, avant la fenêtre de victoire. */
    val solvedHoldMs: Long = 900,
) {
    companion object {
        val INSTANT = Timing(0, 0, 0, 0, 0, 0, 0)
    }
}

enum class CueKind { LAND, CLOSE, UNLOCK }

/** Un son à jouer à l'instant [at] ; [step] monte d'un cran avec la hauteur de la perle posée. */
data class Cue(
    val at: Long,
    val kind: CueKind,
    val step: Int = 0,
)

/** Une perle en vol d'un fil à l'autre. */
data class Flight(
    val from: Int,
    val fromIndex: Int,
    /** Elle part de sa position levée (au-dessus du fil) plutôt que de sa place. */
    val lifted: Boolean,
    val to: Int,
    val toIndex: Int,
    val kind: Kind,
    val start: Long,
)

/** Une perle en vol à un instant donné. */
data class FlightPose(
    val flight: Flight,
    val progress: Float,
)

/**
 * La scène animée du présentoir, en Kotlin pur : elle transforme les événements des règles en une
 * chronologie (la perle se lève, vole d'un fil à l'autre, se pose ; le fermoir du collier fini se
 * referme, celui qu'il tenait s'ouvre ; la perle découverte se retourne) que l'écran lit à chaque image.
 * On peut rejouer pendant une animation : les vols se chevauchent sans se gêner.
 */
class BoardScene(
    private val level: Level,
    private val timing: Timing = Timing(),
) {
    private val flights = ArrayList<Flight>()
    private val closeAt = LongArray(level.size) { NEVER }
    private val unlockAt = LongArray(level.size) { NEVER }
    private val revealAt = LongArray(level.size) { NEVER }
    private val bumpAt = LongArray(level.size) { NEVER }
    private var selected = -1
    private var selectAt = PAST
    private var dropped = -1
    private var dropAt = PAST

    /** Instant où toutes les animations lancées seront finies. */
    var settleAt: Long = PAST
        private set

    /** Remet la scène dans l'état [state], sans animation (reprise, annulation, nouveau niveau). */
    fun reset(state: GameState) {
        flights.clear()
        closeAt.fill(NEVER)
        unlockAt.fill(NEVER)
        revealAt.fill(NEVER)
        bumpAt.fill(NEVER)
        selected = -1
        dropped = -1
        settleAt = PAST
        for (i in 0 until level.size) {
            if (state.isClosed(i)) closeAt[i] = PAST
            if (level.strands[i].lock != null && !state.isLocked(i)) unlockAt[i] = PAST
        }
    }

    /** La perle du bout du fil [strand] se lève : le joueur l'a prise. */
    fun select(
        strand: Int,
        now: Long,
    ) {
        selected = strand
        selectAt = now
        settle(now + timing.liftMs)
    }

    /** La perle levée se repose sur son fil. */
    fun deselect(now: Long) {
        if (selected < 0) return
        dropped = selected
        dropAt = now
        selected = -1
        settle(now + timing.liftMs)
    }

    /** Programme les animations d'un coup joué à l'instant [now] ; renvoie les sons à jouer, dans l'ordre. */
    fun apply(
        events: List<MoveEvent>,
        now: Long,
    ): List<Cue> {
        val cues = ArrayList<Cue>()
        val land = now + timing.flyMs
        flights.removeAll { now >= it.start + timing.flyMs }
        for (event in events) {
            when (event) {
                is MoveEvent.Slid -> {
                    // Une perle reprise avant d'avoir atterri repart de sa place d'arrivée.
                    flights.removeAll { it.to == event.from && it.toIndex == event.fromIndex }
                    flights += Flight(event.from, event.fromIndex, selected == event.from, event.to, event.toIndex, event.kind, now)
                    selected = -1
                    dropped = -1
                    settle(land)
                    cues += Cue(land, CueKind.LAND, event.toIndex)
                }
                is MoveEvent.Revealed -> {
                    revealAt[event.strand] = now
                    settle(now + timing.revealMs)
                }
                is MoveEvent.Closed -> {
                    closeAt[event.strand] = land
                    settle(land + timing.closeMs)
                    cues += Cue(land, CueKind.CLOSE)
                }
                is MoveEvent.Unlocked -> {
                    val at = land + timing.closeMs / 2
                    unlockAt[event.strand] = at
                    settle(at + timing.unlockMs)
                    cues += Cue(at, CueKind.UNLOCK)
                }
            }
        }
        return cues
    }

    /** Le fil [strand] refuse le geste et sursaute à l'instant [now]. */
    fun bump(
        strand: Int,
        now: Long,
    ) {
        bumpAt[strand] = now
        settle(now + timing.bumpMs)
    }

    private fun settle(at: Long) {
        if (at > settleAt) settleAt = at
    }

    fun animating(now: Long): Boolean = now < settleAt

    /** Hauteur de levée (0..1) de la perle du bout du fil [strand]. */
    fun lift(
        strand: Int,
        now: Long,
    ): Float =
        when (strand) {
            selected -> BoardGeometry.easeOut(ratio(now, selectAt, timing.liftMs))
            dropped -> 1f - BoardGeometry.easeOut(ratio(now, dropAt, timing.liftMs))
            else -> 0f
        }

    /** Fil dont la perle est levée, ou -1. */
    val selection: Int get() = selected

    /** Perles en vol à l'instant [now]. */
    fun flying(now: Long): List<FlightPose> =
        flights.filter { now < it.start + timing.flyMs }.map { FlightPose(it, ratio(now, it.start, timing.flyMs)) }

    /** Vrai si la perle de la place ([strand], [index]) est encore en vol vers elle : on ne la dessine pas en place. */
    fun landing(
        strand: Int,
        index: Int,
        now: Long,
    ): Boolean = flights.any { it.to == strand && it.toIndex == index && now < it.start + timing.flyMs }

    /** Avancement de la fermeture du collier du fil [strand] : -1 s'il n'est pas fini. */
    fun closing(
        strand: Int,
        now: Long,
    ): Float = progress(closeAt[strand], now, timing.closeMs)

    /** Avancement de l'ouverture du fermoir du fil [strand] : -1 s'il tient encore. */
    fun unlocking(
        strand: Int,
        now: Long,
    ): Float = progress(unlockAt[strand], now, timing.unlockMs)

    /** Avancement du retournement de la perle découverte au bout du fil [strand] : -1 si aucune. */
    fun revealing(
        strand: Int,
        now: Long,
    ): Float = progress(revealAt[strand], now, timing.revealMs).takeIf { it < 1f } ?: -1f

    /** Avancement du sursaut du fil [strand] : -1 s'il ne sursaute pas. */
    fun bumping(
        strand: Int,
        now: Long,
    ): Float = progress(bumpAt[strand], now, timing.bumpMs).takeIf { it < 1f } ?: -1f

    private fun progress(
        at: Long,
        now: Long,
        duration: Long,
    ): Float = if (at == NEVER || now < at) -1f else ratio(now, at, duration)

    private fun ratio(
        now: Long,
        start: Long,
        duration: Long,
    ): Float = if (duration <= 0) 1f else ((now - start).toFloat() / duration).coerceIn(0f, 1f)

    private companion object {
        const val NEVER = Long.MAX_VALUE
        const val PAST = Long.MIN_VALUE / 4
    }
}
