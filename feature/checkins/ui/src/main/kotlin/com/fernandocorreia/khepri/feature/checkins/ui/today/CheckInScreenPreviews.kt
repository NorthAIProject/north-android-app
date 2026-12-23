package com.fernandocorreia.khepri.feature.checkins.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInCelebration
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import java.time.Instant
import java.time.LocalDate

private val previewGoals = listOf(GoalOption("g1", "Run a half marathon"))

internal val previewToday =
    SavedCheckIn(
        id = "c1",
        date = LocalDate.of(2026, 12, 2),
        mood = 4,
        energy = 2,
        stress = 3,
        sleepQuality = 5,
        wins = "Long run done.",
        challenges = "Rain all morning.",
        notes = "Legs heavy.",
        tags = listOf("travel", "race week"),
        relatedGoalId = "g1",
        relatedGoalTitle = "Run a half marathon",
        source = "android",
        createdAt = Instant.parse("2026-12-02T07:30:00Z"),
        updatedAt = Instant.parse("2026-12-02T07:30:00Z"),
    )

private val previewEmpty = CheckInUiState(page = Loadable.Content(CheckInPage(null, previewGoals)))

private val previewFilled =
    previewEmpty.copy(
        draft = CheckInDraft(mood = 4, energy = 2, stress = 3, wins = "Long run done.", tags = "travel", goalId = "g1")
    )

private val previewStreak = CheckInStreak(days = 7, best = 7, restsHeld = 1, restsUsed = 1)

private val previewSummary =
    CheckInUiState(page = Loadable.Content(CheckInPage(previewToday, previewGoals, previewStreak)))

private val previewCelebrated =
    previewSummary.copy(
        celebration = CheckInCelebration(CheckInMoment("streak", "A full week", "Seven days in a row.")),
        reply = ReplyState.Pending,
    )

@Composable
private fun Preview(state: CheckInUiState, presentation: CheckInPresentation = CheckInPresentation.Section) {
    KhepriTheme { CheckInContent(state, onEvent = {}, presentation = presentation) }
}

@Preview @Composable private fun LoadingPreview() = Preview(CheckInUiState())

@Preview @Composable private fun EmptyPreview() = Preview(previewEmpty)

@Preview
@Composable
private fun FailedPreview() = Preview(CheckInUiState(page = Loadable.Failed(AppError.Network(interrupted = false))))

@Preview @Composable private fun SavingPreview() = Preview(previewFilled.copy(save = ActionState.Running))

@Preview @Composable private fun SummaryPreview() = Preview(previewSummary)

@Preview
@Composable
private fun EditingPreview() = Preview(previewSummary.copy(editing = true, draft = CheckInDraft.of(previewToday)))

@Preview @Composable private fun CelebrationPendingPreview() = Preview(previewCelebrated)

@Preview
@Composable
private fun CelebrationReplyPreview() =
    Preview(
        previewCelebrated.copy(reply = ReplyState.Shown(CheckInReply("Protect tonight's sleep.", isPattern = true)))
    )

@Preview @Composable private fun SheetPreview() = Preview(previewEmpty, CheckInPresentation.Sheet)

@Preview @Composable private fun SheetCelebrationPreview() = Preview(previewCelebrated, CheckInPresentation.Sheet)
