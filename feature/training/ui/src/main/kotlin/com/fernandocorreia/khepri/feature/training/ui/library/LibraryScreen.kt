package com.fernandocorreia.khepri.feature.training.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ChoiceMenu
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SearchField
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.ui.components.ExerciseList
import com.fernandocorreia.khepri.feature.training.ui.components.muscleName

/** The exercise library, on its own page or in a sheet. */
@Composable
fun LibraryScreen(viewModel: LibraryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LibraryContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun LibraryContent(state: LibraryUiState, onEvent: (LibraryEvent) -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.library)
    if (state.isSheet) {
        Column(modifier.fillMaxSize().testTag("library")) {
            SheetTitle(title) { onEvent(LibraryEvent.Close) }
            Library(state, onEvent)
        }
    } else {
        Scaffold(
            modifier = modifier.testTag("library"),
            containerColor = KhepriTheme.colors.background,
            contentColor = KhepriTheme.colors.foreground,
            topBar = { SectionTopBar(title, { onEvent(LibraryEvent.Close) }) },
        ) { padding ->
            Library(state, onEvent, Modifier.padding(padding))
        }
    }
}

@Composable
private fun SheetTitle(title: String, onDone: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onDone, modifier = Modifier.testTag("library-done")) {
            Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Library(state: LibraryUiState, onEvent: (LibraryEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().imePadding()) {
        SearchField(
            state.query,
            stringResource(R.string.push_up_squat_row),
            { onEvent(LibraryEvent.Search(it)) },
            "exercise-search",
        )
        MuscleFilter(
            state.muscle,
            { onEvent(LibraryEvent.Filter(it)) },
            Modifier.padding(horizontal = KhepriTheme.spacing.lg),
        )
        state.stale?.let { StalenessLine(it) }
        ExerciseList(
            state.listed,
            state.art,
            state.error,
            onRetry = { onEvent(LibraryEvent.Retry) },
            onWantArt = { onEvent(LibraryEvent.WantArt(it)) },
            onPick = { onEvent(LibraryEvent.Open(it)) },
        )
    }
}

/** The muscle the library shows, and a menu to show another or all. */
@Composable
private fun MuscleFilter(muscle: String?, onFilter: (String?) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    val all = stringResource(R.string.all_muscles)
    val shown = muscle?.let { muscleName(it) } ?: all
    val spoken = "${stringResource(R.string.muscle)}: $shown"
    // One the menu does not list (the body map has a neck) is still the one shown.
    val keys = LibraryUiState.MUSCLES + listOfNotNull(muscle?.takeUnless { it in LibraryUiState.MUSCLES })
    Box(modifier) {
        FilterChip(
            selected = muscle != null,
            onClick = { isOpen = true },
            label = { Text(shown) },
            trailingIcon = {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).rotate(DOWN),
                )
            },
            colors =
                FilterChipDefaults.filterChipColors(
                    labelColor = KhepriTheme.colors.foreground,
                    iconColor = KhepriTheme.colors.mutedForeground,
                    selectedContainerColor = KhepriTheme.colors.signal,
                    selectedLabelColor = KhepriTheme.colors.primaryForeground,
                    selectedTrailingIconColor = KhepriTheme.colors.primaryForeground,
                ),
            modifier =
                Modifier.semantics {
                        role = Role.DropdownList
                        contentDescription = spoken
                    }
                    .testTag("library-muscle"),
        )
        ChoiceMenu(
            isOpen,
            // The empty key stands for all of them: a menu's nothing chosen is not a choice.
            listOf(ALL to all) + keys.map { it to muscleName(it) },
            muscle ?: ALL,
            onDismiss = { isOpen = false },
            onPick = {
                isOpen = false
                onFilter(it.ifEmpty { null })
            },
            tag = "library-muscle",
        )
    }
}

private const val ALL = ""
private const val DOWN = 90f

@Preview
@Composable
private fun LibraryPreview() {
    val rows =
        listOf(
            ExerciseListing("push-up", "Push-Up", listOf("chest"), "none", hasArt = false),
            ExerciseListing("row", "Bent-Over Row", listOf("lats", "rhomboids"), "barbell", hasArt = false),
        )
    KhepriTheme { LibraryContent(LibraryUiState(listed = rows), onEvent = {}) }
}

@Preview
@Composable
private fun LibraryFailedPreview() {
    KhepriTheme {
        LibraryContent(
            LibraryUiState(isSheet = true, muscle = "quads", error = AppError.Network(interrupted = false)),
            onEvent = {},
        )
    }
}
