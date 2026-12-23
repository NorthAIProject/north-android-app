package com.fernandocorreia.khepri.feature.checkins.ui.earlier

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.HoldSheet
import com.fernandocorreia.khepri.core.ui.ActionState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.Unread
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.weekdayAndDate
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInFormSections
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInFormState

@Composable
fun EditCheckInScreen(viewModel: EditCheckInViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HoldSheet(state.save == ActionState.Running)
    EditCheckInContent(state, viewModel::onEvent, modifier)
}

@Composable
fun EditCheckInContent(
    state: EditCheckInUiState,
    onEvent: (EditCheckInEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = KhepriTheme.spacing
    Surface(
        modifier.fillMaxSize().testTag("edit-check-in-sheet"),
        color = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        Column {
            SheetHeader(
                stringResource(R.string.edit_check_in),
                onCancel = { onEvent(EditCheckInEvent.Cancel) },
                canCancel = state.save != ActionState.Running,
            )
            Column(
                Modifier.fillMaxSize()
                    .imePadding()
                    .testTag("edit-check-in-scroll")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.lg)
                    .padding(top = spacing.sm, bottom = spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
            ) {
                if (state.checkIn == null) {
                    Unread(state.unread, "edit-check-in-unread", onRetry = { onEvent(EditCheckInEvent.Retry) })
                } else {
                    CheckInFormSections(state.form(state.checkIn), onEvent = { onEvent(EditCheckInEvent.Form(it)) })
                }
            }
        }
    }
}

@Composable
private fun EditCheckInUiState.form(checkIn: SavedCheckIn) =
    CheckInFormState(weekdayAndDate(checkIn.date, appLocale()), filed = true, draft, goals, goalMenuOpen, save)

@Preview
@Composable
private fun EditCheckInPreview() {
    KhepriTheme { EditCheckInContent(EditCheckInUiState(), onEvent = {}) }
}
