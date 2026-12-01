package dev.kevin.kevperle.presentation.feedback

import dev.kevin.kevperle.domain.model.GameSettings
import dev.kevin.kevperle.game.BoardFeedback
import dev.kevin.kit.ui.Haptics
import dev.kevin.kit.ui.SoundPlayer

/** Noms des sons de la banque (synthétisés par `outils/sons.py`). */
object Sounds {
    /** Une note par hauteur de perle sur le fil : le collier monte la gamme en se remplissant. */
    const val LAND_STEPS = 7
    const val MUSIC = "musique"
    const val LIFT = "leve"
    const val CLOSE = "fermoir"
    const val UNLOCK = "ouvre"
    const val REFUSED = "refus"
    const val UNDO = "annuler"
    const val HINT = "indice"
    const val UI = "interface"
    const val VICTORY = "victoire"
    const val DEFEAT = "echec"
    const val CHEST = "coffre"

    fun land(step: Int) = "pose_$step"

    fun star(i: Int) = "etoile_$i"

    val ALL: List<String> =
        (0 until LAND_STEPS).map(::land) +
            listOf(MUSIC, LIFT, CLOSE, UNLOCK, REFUSED, UNDO, HINT, UI, VICTORY, DEFEAT, CHEST) +
            (0..2).map(::star)
}

/** Sons et vibrations du jeu, selon les réglages du joueur. */
class GameFeedback(
    private val sounds: SoundPlayer,
    private val haptics: Haptics,
    private val settings: () -> GameSettings,
) : BoardFeedback {
    private val sfx: Float get() = settings().sfx.toFloat()
    private val hapticsOn: Boolean get() = settings().haptics

    override fun lift() {
        sounds.play(Sounds.LIFT, sfx)
        if (hapticsOn) haptics.tick()
    }

    /** Chaque perle posée joue une note d'autant plus haute qu'elle est haut sur son fil. */
    override fun land(step: Int) {
        sounds.play(Sounds.land(step.coerceIn(0, Sounds.LAND_STEPS - 1)), sfx)
        if (hapticsOn) haptics.click()
    }

    override fun close() {
        sounds.play(Sounds.CLOSE, sfx)
        if (hapticsOn) haptics.thud(CLOSE_THUD)
    }

    override fun unlock() {
        sounds.play(Sounds.UNLOCK, sfx)
        if (hapticsOn) haptics.click()
    }

    override fun refused() {
        sounds.play(Sounds.REFUSED, sfx)
        if (hapticsOn) haptics.thud(REFUSED_THUD)
    }

    override fun undo() {
        sounds.play(Sounds.UNDO, sfx)
        if (hapticsOn) haptics.tick()
    }

    override fun hint() {
        sounds.play(Sounds.HINT, sfx)
        if (hapticsOn) haptics.tick()
    }

    override fun win() {
        sounds.play(Sounds.VICTORY, sfx)
        if (hapticsOn) haptics.success()
    }

    override fun lose() {
        sounds.play(Sounds.DEFEAT, sfx)
        if (hapticsOn) haptics.failure()
    }

    fun ui() {
        sounds.play(Sounds.UI, sfx)
        if (hapticsOn) haptics.tick()
    }

    fun star(i: Int) {
        sounds.play(Sounds.star(i.coerceIn(0, 2)), sfx)
        if (hapticsOn) haptics.click()
    }

    fun chest() {
        sounds.play(Sounds.CHEST, sfx)
        if (hapticsOn) haptics.success()
    }

    /** Musique d'ambiance (coupée si le volume est nul). */
    fun music() {
        val v = settings().music.toFloat()
        if (v <= 0f) sounds.stopLoop() else sounds.loop(Sounds.MUSIC, v)
    }

    fun suspend(background: Boolean) = sounds.suspendAll(background)

    private companion object {
        const val CLOSE_THUD = 0.5f
        const val REFUSED_THUD = 0.8f
    }
}
