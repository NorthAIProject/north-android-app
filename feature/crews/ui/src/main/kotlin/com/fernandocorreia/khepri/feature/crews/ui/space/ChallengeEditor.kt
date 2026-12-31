package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind

/** The owner's weekly challenge: what, and how many times. Set only when it differs from the [current] one. */
@Composable
internal fun ChallengeEditor(
    current: Challenge?,
    state: CrewSpaceUiState,
    onEvent: (CrewSpaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft ?: current.toDraft()
    val canEdit = !state.settingChallenge
    GroupedSection(modifier, header = stringResource(R.string.weekly_challenge)) {
        KindRow(draft.kind, canEdit) { kind -> onEvent(CrewSpaceEvent.Challenge { it.copy(kind = kind) }) }
        if (draft.kind != null) {
            StepperRow(
                if (draft.target == 1) stringResource(R.string.once_a_week)
                else stringResource(R.string.x_times_a_week, draft.target),
                draft.target,
                Challenge.TARGETS,
                { target -> onEvent(CrewSpaceEvent.Challenge { it.copy(target = target) }) },
                "challenge-target",
                enabled = canEdit,
            )
        }
        NavigationRow(
            stringResource(R.string.set_challenge),
            { onEvent(CrewSpaceEvent.SetChallenge) },
            Modifier.testTag("set-challenge"),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            enabled = canEdit && draft.challenge != current,
        )
        state.challengeError?.let { ControlRow { ErrorLine(it, "challenge-error") } }
    }
}

@Composable
private fun KindRow(kind: ChallengeKind?, enabled: Boolean, onPick: (ChallengeKind?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    MenuRow(
        label = stringResource(R.string.what),
        value = stringResource(kind.label),
        options = KINDS.map { it to stringResource(it.label) },
        chosen = kind,
        open = open,
        onOpen = { open = true },
        onDismiss = { open = false },
        onPick = {
            open = false
            onPick(it)
        },
        tag = "challenge-kind",
        enabled = enabled,
    )
}

private val KINDS = listOf(null) + ChallengeKind.entries

private val ChallengeKind?.label: Int
    @StringRes
    get() =
        when (this) {
            null -> R.string.no_challenge
            ChallengeKind.CheckIns -> R.string.check_ins
            ChallengeKind.Workouts -> R.string.workouts
        }

@Preview
@Composable
private fun ChallengeEditorPreview() {
    KhepriTheme { ChallengeEditor(Challenge(ChallengeKind.CheckIns, 5), CrewSpaceUiState(""), onEvent = {}) }
}
