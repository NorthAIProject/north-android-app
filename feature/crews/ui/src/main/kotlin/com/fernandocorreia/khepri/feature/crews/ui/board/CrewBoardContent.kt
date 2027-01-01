package com.fernandocorreia.khepri.feature.crews.ui.board

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageBody
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.crews.domain.model.Crew
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewBoard
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.components.challengeText
import com.fernandocorreia.khepri.feature.crews.ui.components.previewBoard

/** Everybody's day, streak and week, the challenge, and the way out. */
@Composable
internal fun CrewBoardContent(
    state: CrewBoardUiState,
    onEvent: (CrewBoardEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PageBody(
        page = state.page,
        onRefresh = { onEvent(CrewBoardEvent.Refresh) },
        tag = "crew-board",
        modifier = modifier,
        failedTitle = stringResource(R.string.this_crew_did_not_load),
    ) { board ->
        Members(board, state, onEvent)
        InviteSection(board.crew)
        if (board.isOwner) ChallengeEditor(board.challenge, state, onEvent)
        GroupedSection {
            NavigationRow(
                stringResource(R.string.leave_crew),
                { onEvent(CrewBoardEvent.AskToLeave) },
                Modifier.testTag("leave-crew"),
                chevron = false,
                tint = KhepriTheme.colors.destructive,
                enabled = !state.leaving,
            )
            state.leaveError?.let { ControlRow { ErrorLine(it, "leave-crew-error") } }
        }
    }
    state.question?.let { Question(it, onEvent) }
}

@Composable
private fun Members(board: CrewBoard, state: CrewBoardUiState, onEvent: (CrewBoardEvent) -> Unit) {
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
private fun Question(question: BoardQuestion, onEvent: (CrewBoardEvent) -> Unit) {
    val (title, yes) =
        when (question) {
            is BoardQuestion.Block ->
                stringResource(R.string.block_x_you_wont_see_each_others, question.member.name) to R.string.block
            BoardQuestion.Leave -> stringResource(R.string.leave_this_crew) to R.string.leave
        }
    QuestionDialog(
        title = title,
        text = null,
        onDismiss = { onEvent(CrewBoardEvent.No) },
        confirm = {
            DialogAnswer(stringResource(yes), "crew-yes", { onEvent(CrewBoardEvent.Yes) }, destructive = true)
        },
        dismiss = { DialogAnswer(stringResource(R.string.cancel), "crew-no", { onEvent(CrewBoardEvent.No) }) },
    )
}

@Preview
@Composable
private fun CrewBoardPreview() {
    KhepriTheme {
        CrewBoardContent(CrewBoardUiState(PageState(Loadable.Content(previewBoard))), onEvent = {})
    }
}
