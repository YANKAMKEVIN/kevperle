package dev.kevin.kevperle.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.kevin.kevperle.domain.campaign.Lesson
import dev.kevin.kevperle.domain.model.Refusal
import dev.kevin.kevperle.domain.session.Hint
import dev.kevin.kevperle.domain.session.HintReason
import dev.kevin.kevperle.game.GameUiState
import dev.kevin.kevperle.game.RefusedTap
import dev.kevin.kevperle.resources.Res
import dev.kevin.kevperle.resources.dead_end
import dev.kevin.kevperle.resources.hint_close
import dev.kevin.kevperle.resources.hint_none
import dev.kevin.kevperle.resources.hint_park
import dev.kevin.kevperle.resources.hint_park_under
import dev.kevin.kevperle.resources.hint_stack
import dev.kevin.kevperle.resources.hint_unlock
import dev.kevin.kevperle.resources.lesson_clasps
import dev.kevin.kevperle.resources.lesson_empty
import dev.kevin.kevperle.resources.lesson_hidden
import dev.kevin.kevperle.resources.lesson_lengths
import dev.kevin.kevperle.resources.lesson_match
import dev.kevin.kevperle.resources.lesson_tap
import dev.kevin.kevperle.resources.lesson_undo
import dev.kevin.kevperle.resources.refused_closed
import dev.kevin.kevperle.resources.refused_empty
import dev.kevin.kevperle.resources.refused_full
import dev.kevin.kevperle.resources.refused_locked
import dev.kevin.kevperle.resources.refused_mismatch
import dev.kevin.kevperle.resources.upcoming
import dev.kevin.kevperle.ui.components.PerleIcons
import dev.kevin.kevperle.ui.text.beadName
import dev.kevin.kevperle.ui.text.label
import dev.kevin.kevperle.ui.theme.Dimens
import dev.kevin.kevperle.ui.theme.PerleColors
import dev.kevin.kevperle.ui.theme.PerleTheme
import dev.kevin.kevperle.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class Tone(
    val background: Color,
    val border: Color,
) {
    INFO(PerleColors.Paper, PerleColors.SandLine),
    ADVICE(PerleColors.Paper, PerleColors.Sun),
    WARNING(PerleColors.Paper, PerleColors.Danger),
}

private class Message(
    val text: String,
    val tone: Tone,
    val icon: ImageVector?,
)

/**
 * Bandeau de conseil, de hauteur fixe : une seule phrase à la fois, la plus utile sur le moment
 * (pourquoi le geste est refusé, l'indice demandé, l'impasse, la leçon du niveau, la nouveauté qui approche).
 */
@Composable
fun MessageStrip(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    val message = messageFor(state)
    Box(
        modifier.fillMaxWidth().height(Dimens.messageStrip).padding(horizontal = Spacing.m, vertical = Spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        if (message != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(Dimens.cardRadius))
                    .background(message.tone.background)
                    .border(Dimens.border, message.tone.border, RoundedCornerShape(Dimens.cardRadius))
                    .padding(horizontal = Spacing.m, vertical = Spacing.xxs)
                    .testTag("conseil")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (message.icon != null) {
                    Icon(message.icon, contentDescription = null, tint = PerleColors.Ink, modifier = Modifier.size(Dimens.star))
                }
                Text(message.text, style = PerleTheme.type.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun messageFor(state: GameUiState): Message? {
    val refused = state.refused
    val hint = state.hint
    val lesson = state.lesson
    val upcoming = state.upcoming
    return when {
        refused != null -> Message(refusalText(state, refused), Tone.WARNING, PerleIcons.Lock)
        hint is Hint.Play -> Message(hintText(hint), Tone.ADVICE, PerleIcons.Hint)
        hint == Hint.Undo || state.deadEnd -> Message(stringResource(Res.string.dead_end), Tone.WARNING, PerleIcons.Undo)
        hint == Hint.None -> Message(stringResource(Res.string.hint_none), Tone.ADVICE, PerleIcons.Hint)
        lesson != null -> Message(stringResource(lesson.text), Tone.ADVICE, null)
        upcoming != null ->
            Message(stringResource(Res.string.upcoming, upcoming.level, stringResource(upcoming.label)), Tone.INFO, PerleIcons.Lock)
        else -> null
    }
}

/** Un geste refusé dit toujours pourquoi, et nomme le collier qui tient un fermoir. */
@Composable
private fun refusalText(
    state: GameUiState,
    refused: RefusedTap,
): String =
    when (refused.reason) {
        Refusal.EMPTY -> stringResource(Res.string.refused_empty)
        Refusal.CLOSED -> stringResource(Res.string.refused_closed)
        Refusal.FULL -> stringResource(Res.string.refused_full)
        Refusal.MISMATCH -> stringResource(Res.string.refused_mismatch)
        Refusal.LOCKED -> {
            val lock =
                state.game.level.strands[refused.strand]
                    .lock
            stringResource(Res.string.refused_locked, if (lock != null) beadName(lock) else "")
        }
    }

/** L'indice dit pourquoi cette perle : c'est ce qui apprend à jouer. */
@Composable
private fun hintText(hint: Hint.Play): String {
    val bead = beadName(hint.kind)
    val under = hint.under
    return when (hint.reason) {
        HintReason.CLOSE -> stringResource(Res.string.hint_close, bead)
        HintReason.UNLOCK -> stringResource(Res.string.hint_unlock, bead)
        HintReason.STACK -> stringResource(Res.string.hint_stack, bead)
        HintReason.PARK ->
            if (under != null && under != hint.kind) {
                stringResource(Res.string.hint_park_under, bead, beadName(under))
            } else {
                stringResource(Res.string.hint_park, bead)
            }
    }
}

private val Lesson.text: StringResource
    get() =
        when (this) {
            Lesson.TAP -> Res.string.lesson_tap
            Lesson.MATCH -> Res.string.lesson_match
            Lesson.EMPTY -> Res.string.lesson_empty
            Lesson.UNDO -> Res.string.lesson_undo
            Lesson.LENGTHS -> Res.string.lesson_lengths
            Lesson.HIDDEN -> Res.string.lesson_hidden
            Lesson.CLASPS -> Res.string.lesson_clasps
        }
