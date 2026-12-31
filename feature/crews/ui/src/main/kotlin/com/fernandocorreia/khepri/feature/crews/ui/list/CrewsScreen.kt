package com.fernandocorreia.khepri.feature.crews.ui.list

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionPage
import com.fernandocorreia.khepri.feature.crews.ui.components.people
import com.fernandocorreia.khepri.feature.crews.ui.components.previewCrew

/** Your crews, and a new one. */
@Composable
fun CrewsScreen(viewModel: CrewsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CrewsContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun CrewsContent(state: CrewsUiState, onEvent: (CrewsEvent) -> Unit, modifier: Modifier = Modifier) {
    SectionPage(
        title = stringResource(R.string.crews),
        page = state.page,
        onBack = { onEvent(CrewsEvent.Back) },
        onRefresh = { onEvent(CrewsEvent.Refresh) },
        tag = "crews",
        modifier = modifier,
        actions = {
            IconButton(onClick = { onEvent(CrewsEvent.New) }, modifier = Modifier.testTag("new-crew")) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.new_crew))
            }
        },
        failedTitle = stringResource(R.string.crews_did_not_load),
    ) { crews ->
        if (crews.isEmpty()) {
            Text(
                stringResource(R.string.a_crew_is_a_small_group_who_keep_each),
                Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("crews-empty"),
                style = MaterialTheme.typography.bodyMedium,
                color = KhepriTheme.colors.mutedForeground,
            )
        } else {
            GroupedSection {
                crews.forEach { crew ->
                    NavigationRow(
                        crew.name,
                        { onEvent(CrewsEvent.Open(crew)) },
                        Modifier.testTag("crew-${crew.id}"),
                        value = people(crew.members),
                        badge = state.unread.of(crew.id),
                    )
                }
            }
        }
    }
    state.naming?.let { NewCrewDialog(it, onEvent) }
}

@Preview
@Composable
private fun CrewsPreview() {
    KhepriTheme { CrewsContent(CrewsUiState(PageState(Loadable.Content(listOf(previewCrew)))), onEvent = {}) }
}
