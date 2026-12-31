package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.challengeText
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard

/** One crew: everybody's day, streak and week, the challenge, and the way out. */
@Composable
fun CrewSpaceScreen(crewId: String, viewModel: CrewSpaceViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConsumeAsks(
        pick = { ask -> (ask as? ScreenAsk.SwitchChannel)?.takeIf { it.crewId.equals(crewId, ignoreCase = true) } }
    ) {
        viewModel.onEvent(CrewSpaceEvent.Reopened)
    }
    CrewSpaceContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun CrewSpaceContent(
    state: CrewSpaceUiState,
    onEvent: (CrewSpaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        title = state.title,
        page = state.page,
        onBack = { onEvent(CrewSpaceEvent.Back) },
        onRefresh = { onEvent(CrewSpaceEvent.Refresh) },
        tag = "crew",
        modifier = modifier,
        failedTitle = stringResource(R.string.this_crew_did_not_load),
    ) { board ->
        Members(board, state, onEvent)
        InviteSection(board.crew)
        if (board.isOwner) ChallengeEditor(board.challenge, state, onEvent)
        GroupedSection {
            NavigationRow(
                stringResource(R.string.leave_crew),
                { onEvent(CrewSpaceEvent.AskToLeave) },
                Modifier.testTag("leave-crew"),
                chevron = false,
                tint = KhepriTheme.colors.destructive,
                enabled = !state.leaving,
            )
            state.leaveError?.let { ControlRow { ErrorLine(it, "leave-crew-error") } }
        }
    }
    if (state.isGone) Gone(onEvent) else state.question?.let { Question(it, onEvent) }
}

@Composable
private fun Members(board: CrewBoard, state: CrewSpaceUiState, onEvent: (CrewSpaceEvent) -> Unit) {
    GroupedSection(header = stringResource(R.string.today), footer = challengeText(board.challenge)) {
        board.members.forEach { member ->
            Column {
                MemberRow(
                    member,
                    board.challenge,
                    canRemove = board.isOwner,
                    enabled = member.id !in state.changing,
                    onEvent = onEvent,
                )
                state.refused[member.id]?.let { ControlRow { ErrorLine(it, "member-error") } }
            }
        }
    }
}

@Composable
private fun InviteSection(crew: Crew) {
    val context = LocalContext.current
    val message = stringResource(R.string.join_x_on_rumosol, crew.name)
    GroupedSection(footer = stringResource(R.string.anyone_with_the_link_can_join)) {
        NavigationRow(
            stringResource(R.string.invite_to_the_crew),
            onClick = { context.shareText("$message\n${crew.joinUrl}") },
            modifier = Modifier.testTag("invite-to-crew"),
            icon = painterResource(CrewsR.drawable.ic_person_add),
            chevron = false,
        )
    }
}

@Composable
private fun Question(question: BoardQuestion, onEvent: (CrewSpaceEvent) -> Unit) {
    val (title, yes) =
        when (question) {
            is BoardQuestion.Block ->
                stringResource(R.string.block_x_you_wont_see_each_others, question.member.name) to R.string.block
            BoardQuestion.Leave -> stringResource(R.string.leave_this_crew) to R.string.leave
        }
    QuestionDialog(
        title = title,
        text = null,
        onDismiss = { onEvent(CrewSpaceEvent.No) },
        confirm = {
            DialogAnswer(stringResource(yes), "crew-yes", { onEvent(CrewSpaceEvent.Yes) }, destructive = true)
        },
        dismiss = { DialogAnswer(stringResource(R.string.cancel), "crew-no", { onEvent(CrewSpaceEvent.No) }) },
    )
}

@Composable
private fun Gone(onEvent: (CrewSpaceEvent) -> Unit) {
    QuestionDialog(
        title = stringResource(R.string.youre_no_longer_in_this_crew),
        text = null,
        onDismiss = { onEvent(CrewSpaceEvent.Back) },
        confirm = { DialogAnswer(stringResource(R.string.ok), "crew-gone", { onEvent(CrewSpaceEvent.Back) }) },
        dismiss = {},
    )
}

@Preview
@Composable
private fun CrewSpacePreview() {
    KhepriTheme {
        CrewSpaceContent(CrewSpaceUiState("", PageState(Loadable.Content(previewBoard))), onEvent = {})
    }
}
