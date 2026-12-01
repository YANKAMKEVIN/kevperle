package dev.kevin.kevperle.ui.text

import androidx.compose.runtime.Composable
import dev.kevin.kevperle.domain.campaign.Feature
import dev.kevin.kevperle.domain.model.Kind
import dev.kevin.kevperle.domain.model.Shape
import dev.kevin.kevperle.resources.Res
import dev.kevin.kevperle.resources.bead_named
import dev.kevin.kevperle.resources.feature_clasps
import dev.kevin.kevperle.resources.feature_hidden
import dev.kevin.kevperle.resources.feature_lengths
import dev.kevin.kevperle.resources.kind_ciel
import dev.kevin.kevperle.resources.kind_corail
import dev.kevin.kevperle.resources.kind_indigo
import dev.kevin.kevperle.resources.kind_menthe
import dev.kevin.kevperle.resources.kind_prune
import dev.kevin.kevperle.resources.kind_safran
import dev.kevin.kevperle.resources.kind_terre
import dev.kevin.kevperle.resources.shape_carre
import dev.kevin.kevperle.resources.shape_fleur
import dev.kevin.kevperle.resources.shape_goutte
import dev.kevin.kevperle.resources.shape_hexagone
import dev.kevin.kevperle.resources.shape_losange
import dev.kevin.kevperle.resources.shape_rond
import dev.kevin.kevperle.resources.shape_triangle
import dev.kevin.kevperle.resources.stage_0
import dev.kevin.kevperle.resources.stage_1
import dev.kevin.kevperle.resources.stage_2
import dev.kevin.kevperle.resources.stage_3
import dev.kevin.kevperle.resources.stage_4
import dev.kevin.kevperle.resources.stage_5
import dev.kevin.kevperle.resources.win_title_0
import dev.kevin.kevperle.resources.win_title_1
import dev.kevin.kevperle.resources.win_title_2
import dev.kevin.kevperle.resources.win_title_3
import dev.kevin.kevperle.resources.win_title_4
import dev.kevin.kevperle.resources.win_title_5
import dev.kevin.kevperle.resources.win_title_6
import dev.kevin.kevperle.resources.win_title_7
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Nom d'une sorte de perle (la couleur n'est jamais seule : forme à l'écran, nom à l'oral). */
val Kind.label: StringResource
    get() =
        when (this) {
            Kind.CORAIL -> Res.string.kind_corail
            Kind.INDIGO -> Res.string.kind_indigo
            Kind.SAFRAN -> Res.string.kind_safran
            Kind.MENTHE -> Res.string.kind_menthe
            Kind.PRUNE -> Res.string.kind_prune
            Kind.CIEL -> Res.string.kind_ciel
            Kind.TERRE -> Res.string.kind_terre
        }

/** Nom d'une forme de perle. */
val Shape.label: StringResource
    get() =
        when (this) {
            Shape.ROND -> Res.string.shape_rond
            Shape.LOSANGE -> Res.string.shape_losange
            Shape.CARRE -> Res.string.shape_carre
            Shape.TRIANGLE -> Res.string.shape_triangle
            Shape.GOUTTE -> Res.string.shape_goutte
            Shape.HEXAGONE -> Res.string.shape_hexagone
            Shape.FLEUR -> Res.string.shape_fleur
        }

/** « corail ronde », « indigo en losange » : la sorte et sa forme, pour les textes et les lecteurs d'écran. */
@Composable
fun beadName(kind: Kind): String = stringResource(Res.string.bead_named, stringResource(kind.label), stringResource(kind.shape.label))

/** Nom d'un monde de la campagne. */
fun stageName(stage: Int): StringResource =
    when (stage) {
        0 -> Res.string.stage_0
        1 -> Res.string.stage_1
        2 -> Res.string.stage_2
        3 -> Res.string.stage_3
        4 -> Res.string.stage_4
        else -> Res.string.stage_5
    }

/** Nom d'une nouveauté de la campagne. */
val Feature.label: StringResource
    get() =
        when (this) {
            Feature.LENGTHS -> Res.string.feature_lengths
            Feature.HIDDEN -> Res.string.feature_hidden
            Feature.CLASPS -> Res.string.feature_clasps
        }

/** Titres de victoire : ils tournent d'un niveau à l'autre. */
fun victoryTitle(index: Int): StringResource =
    when (index) {
        0 -> Res.string.win_title_0
        1 -> Res.string.win_title_1
        2 -> Res.string.win_title_2
        3 -> Res.string.win_title_3
        4 -> Res.string.win_title_4
        5 -> Res.string.win_title_5
        6 -> Res.string.win_title_6
        else -> Res.string.win_title_7
    }
