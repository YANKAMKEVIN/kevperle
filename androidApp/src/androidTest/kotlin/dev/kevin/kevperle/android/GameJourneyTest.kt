package dev.kevin.kevperle.android

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kevin.kevperle.domain.campaign.Campaign
import dev.kevin.kevperle.domain.model.Move
import dev.kevin.kevperle.domain.rules.Rules
import dev.kevin.kevperle.domain.solver.Solver
import dev.kevin.kit.i18n.AppLanguage
import dev.kevin.kit.i18n.LanguagePreference
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Parcours complet sur un vrai Android : accueil, premier niveau gagné en un geste, niveaux suivants,
 * geste refusé, piège et échec annulé, retour système (pause), reprise après fermeture, écrin et réglages.
 * Mesure le temps jusqu'au premier geste et prend une capture à chaque étape (récupérées par la CI).
 */
@RunWith(AndroidJUnit4::class)
class GameJourneyTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var launchedAt = 0L

    @Before
    fun launch() {
        context
            .getSharedPreferences("kevperle", 0)
            .edit()
            .clear()
            // La CI tourne en anglais : le parcours se joue en français, la langue d'origine du jeu.
            .putString(LanguagePreference.KEY, AppLanguage.FRENCH.code)
            .commit()
        launchedAt = SystemClock.elapsedRealtime()
        scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAST, true))
    }

    @After
    fun close() = scenario.close()

    private fun ComposeTestRule.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeTestRule.waitTag(tag: String) = waitUntil(TIMEOUT) { exists(tag) }

    private fun ComposeTestRule.waitGone(tag: String) = waitUntil(TIMEOUT) { !exists(tag) }

    private fun ComposeTestRule.tap(tag: String) {
        waitTag(tag)
        // Un bouton au bas d'un écran qui défile doit d'abord être amené à l'écran.
        if (onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag(tag).performScrollTo()
        }
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val shot: Bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "captures").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    /** Le geste du jeu : toucher le fil de départ, puis celui d'arrivée. */
    private fun play(move: Move) {
        rule.tap("fil-${move.from}")
        rule.tap("fil-${move.to}")
    }

    private fun win(number: Int) {
        Solver.solve(Rules.initial(Campaign.level(number))).moves.forEach { play(it) }
        rule.waitTag("victoire")
    }

    private fun next() {
        rule.tap("suivant")
        rule.waitGone("victoire")
    }

    @Test
    fun deLAccueilAuCinquiemeNiveau() {
        // Premier geste : accueil, un bouton, le plateau. Moins de dix secondes, deux écrans.
        rule.waitTag("ecran-accueil")
        capture("01-accueil")
        rule.tap("jouer")
        rule.waitTag("fil-0")
        val firstGesture = SystemClock.elapsedRealtime() - launchedAt
        assertTrue("Premier geste possible après $firstGesture ms", firstGesture < FIRST_GESTURE_MS)
        capture("02-niveau-1")
        rule.tap("fil-1")
        capture("03-perle-levee")
        rule.tap("fil-0")
        rule.waitTag("victoire")
        capture("04-victoire")
        next()

        // Niveau 2 : l'indigo ne se pose pas sur le corail, et l'écran dit pourquoi.
        play(Move(0, 2))
        capture("05-refus")
        win(2)
        next()
        win(TRAP - 1)
        next()

        // Niveau 4, le piège : échec expliqué, annulé d'un toucher.
        capture("06-niveau-4")
        play(Move(0, 2))
        rule.waitTag("echec")
        capture("07-echec")
        rule.tap("annuler-dernier")
        rule.waitGone("echec")
        win(TRAP)
        next()

        // Niveau 5 : un coup, retour système (pause), puis l'appli se ferme et reprend la partie.
        val five = Solver.solve(Rules.initial(Campaign.level(TRAP + 1))).moves
        play(five.first())
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitTag("pause-fenetre")
        capture("08-pause")
        rule.tap("accueil")
        rule.waitTag("ecran-accueil")
        capture("09-accueil-en-cours")
        scenario.recreate()
        rule.waitTag("ecran-accueil")
        rule.tap("jouer")
        rule.waitTag("ecran-partie")
        capture("10-reprise")
        // Sans la reprise, la suite de la solution ne gagnerait pas.
        five.drop(1).forEach { play(it) }
        rule.waitTag("victoire")
        rule.tap("victoire-accueil")
        rule.waitTag("ecran-accueil")

        // Écrin et réglages.
        rule.tap("ecrin")
        rule.waitTag("ecran-ecrin")
        capture("11-ecrin")
        rule.tap("retour")
        rule.waitTag("ecran-accueil")
        rule.tap("reglages")
        rule.waitTag("ecran-reglages")
        capture("12-reglages")
        rule.tap("retour")
        rule.waitTag("ecran-accueil")
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val PNG_QUALITY = 100
        const val FIRST_GESTURE_MS = 10_000L
        const val TRAP = 4
    }
}
