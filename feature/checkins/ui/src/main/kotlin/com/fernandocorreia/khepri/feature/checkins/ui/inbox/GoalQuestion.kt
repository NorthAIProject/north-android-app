package com.fernandocorreia.khepri.feature.checkins.ui.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption

/** iOS's "Which goal?": a tap on one files the item as a note on it. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GoalQuestion(
    goals: List<GoalOption>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { DialogAnswer(stringResource(R.string.cancel), "inbox-goal-cancel", onDismiss) },
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.which_goal)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                goals.forEach { goal ->
                    Text(
                        goal.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = KhepriTheme.colors.foreground,
                        modifier =
                            Modifier.fillMaxWidth()
                                .clickable(role = Role.Button) { onPick(goal.id) }
                                .testTag("inbox-goal-${goal.id}")
                                .heightIn(min = 48.dp)
                                .wrapContentHeight()
                                .padding(vertical = KhepriTheme.spacing.sm),
                    )
                }
            }
        },
        containerColor = KhepriTheme.colors.surface,
        titleContentColor = KhepriTheme.colors.foreground,
    )
}

@Preview
@Composable
private fun GoalQuestionPreview() {
    KhepriTheme { GoalQuestion(listOf(GoalOption("g1", "Run a half marathon")), onPick = {}, onDismiss = {}) }
}
