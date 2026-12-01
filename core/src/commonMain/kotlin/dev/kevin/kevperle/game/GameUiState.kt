package dev.kevin.kevperle.game

import dev.kevin.kevperle.domain.campaign.Feature
import dev.kevin.kevperle.domain.campaign.Lesson
import dev.kevin.kevperle.domain.model.GameState
import dev.kevin.kevperle.domain.model.LossReason
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.session.Hint

/** Ce qu'on joue : un niveau de la campagne, ou le collier du jour. */
sealed interface GameMode {
    data class Route(
        val number: Int,
    ) : GameMode

    data class Daily(
        val day: Long,
    ) : GameMode
}

/** Fenêtre affichée par-dessus le plateau (le plateau ne bouge jamais). */
sealed interface Overlay {
    data object None : Overlay

    data object Pause : Overlay

    data class Won(
        val stars: Int,
        /** Numéro du titre de victoire (ils changent à chaque fois). */
        val title: Int,
        /** Gestes joués pour gagner : la phrase de victoire les nomme. */
        val moves: Int,
        /** Niveaux restants avant le prochain coffre (campagne seulement). */
        val toChest: Int,
        /** Monde dont le coffre vient de s'ouvrir, ou -1. */
        val chest: Int,
        /** Nouveauté qui arrive au niveau suivant. */
        val unlocks: Feature?,
        /** Série de jours après ce collier du jour, ou 0 sur la campagne. */
        val streak: Int,
    ) : Overlay

    data class Lost(
        val reason: LossReason,
    ) : Overlay
}

/** Un geste refusé : l'écran montre quel fil et dit pourquoi. */
data class RefusedTap(
    val strand: Int,
    val reason: Refusal,
    /** Change à chaque refus, pour rejouer l'effet. */
    val stamp: Int,
)

data class GameUiState(
    val mode: GameMode,
    val game: GameState,
    /** Fil dont la perle du bout est levée (premier toucher), ou `null`. */
    val selected: Int? = null,
    /** Fils qui peuvent recevoir la perle levée : aperçu avant de la poser. */
    val targets: List<Int> = emptyList(),
    val canUndo: Boolean = false,
    /** Gestes joués depuis le début du niveau. */
    val moves: Int = 0,
    /** La position ne peut plus être gagnée : le bouton Annuler se signale. */
    val deadEnd: Boolean = false,
    val hint: Hint? = null,
    val refused: RefusedTap? = null,
    val lesson: Lesson? = null,
    /** Coup montré par la main du tutoriel (d'abord le fil de départ, puis celui d'arrivée). */
    val pointAt: Move? = null,
    val overlay: Overlay = Overlay.None,
    /** Prochaine nouveauté de la campagne, annoncée sous le plateau. */
    val upcoming: Feature? = null,
) {
    /** Fil que la main ou l'indice désigne maintenant : le départ, ou l'arrivée une fois la perle levée. */
    val guide: Int?
        get() {
            val move = (hint as? Hint.Play)?.move ?: pointAt ?: return null
            return if (selected == move.from) move.to else move.from
        }
}

sealed interface GameEvent {
    data class StrandTapped(
        val strand: Int,
    ) : GameEvent

    data object UndoClicked : GameEvent

    data object HintClicked : GameEvent

    data object RestartClicked : GameEvent

    data object PauseClicked : GameEvent

    data object ResumeClicked : GameEvent

    data object HintDismissed : GameEvent

    /** Gérés par l'écran (navigation) : niveau suivant et retour à l'accueil. */
    data object NextClicked : GameEvent

    data object HomeClicked : GameEvent
}

/** Sons et vibrations du plateau (fournis par l'appli, muets en test). */
interface BoardFeedback {
    /** La perle du bout se lève. */
    fun lift()

    /** La perle se pose ; [step] monte avec sa hauteur sur le fil. */
    fun land(step: Int)

    /** Un collier est fini : son fermoir se referme. */
    fun close()

    /** Un fermoir s'ouvre. */
    fun unlock()

    fun refused()

    fun undo()

    fun hint()

    fun win()

    fun lose()

    object Silent : BoardFeedback {
        override fun lift() = Unit

        override fun land(step: Int) = Unit

        override fun close() = Unit

        override fun unlock() = Unit

        override fun refused() = Unit

        override fun undo() = Unit

        override fun hint() = Unit

        override fun win() = Unit

        override fun lose() = Unit
    }
}
