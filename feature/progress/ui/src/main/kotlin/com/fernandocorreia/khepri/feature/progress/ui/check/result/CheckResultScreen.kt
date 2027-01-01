package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.PageFrame
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.StalenessLine
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReading
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.target
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.check.DeleteCheckQuestion
import com.fernandocorreia.khepri.feature.progress.ui.check.FigureTile
import com.fernandocorreia.khepri.feature.progress.ui.check.HiddenFromRecents
import com.fernandocorreia.khepri.feature.progress.ui.check.LockedPhotosRow
import com.fernandocorreia.khepri.feature.progress.ui.check.PhotoFrame
import com.fernandocorreia.khepri.feature.progress.ui.check.UnlockFor
import com.fernandocorreia.khepri.feature.progress.ui.check.figures
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.check.note
import com.fernandocorreia.khepri.feature.progress.ui.check.percentText
import com.fernandocorreia.khepri.feature.progress.ui.check.rememberPhotoUnlock
import com.fernandocorreia.khepri.feature.progress.ui.check.text
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** What one check came to. */
@Composable
fun CheckResultScreen(viewModel: CheckResultViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HiddenFromRecents()
    val unlock = rememberPhotoUnlock { _, isProved -> viewModel.onEvent(CheckResultEvent.Unlocked(isProved)) }
    CheckResultContent(state, viewModel::onEvent, onUnlock = { unlock(UnlockFor.Showing) }, modifier)
}

@Composable
internal fun CheckResultContent(
    state: CheckResultUiState,
    onEvent: (CheckResultEvent) -> Unit,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.testTag("progress-result"),
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
        topBar = { SectionTopBar(stringResource(R.string.progress_check), { onEvent(CheckResultEvent.Back) }) },
    ) { padding ->
        PageFrame(
            state.page,
            onRefresh = { onEvent(CheckResultEvent.Refresh) },
            tag = "progress-result",
            modifier = Modifier.padding(padding),
        ) { shown ->
            Column(
                Modifier.fillMaxSize()
                    .testTag("progress-result-scroll")
                    .verticalScroll(rememberScrollState())
                    .padding(KhepriTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
            ) {
                state.page.stale?.let { StalenessLine(it) }
                Result(shown, state, onEvent, onUnlock)
            }
        }
    }
    if (state.isAsking) {
        DeleteCheckQuestion(
            onClose = { onEvent(CheckResultEvent.AskToDelete(open = false)) },
            onDelete = { onEvent(CheckResultEvent.Delete) },
        )
    }
}

@Composable
private fun Result(
    shown: ShownCheck,
    state: CheckResultUiState,
    onEvent: (CheckResultEvent) -> Unit,
    onUnlock: () -> Unit,
) {
    val check = shown.check
    val composition = check.composition
    Text(
        abbreviatedDate(check.measuredOn, appLocale()),
        Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
    FatSection(check, onOpenBodyAndGoal = { onEvent(CheckResultEvent.OpenBodyAndGoal) })
    if (composition != null) FiguresSection(check, state.units)
    composition?.target?.let { TargetSection(check.id, it, composition.leanKg, state.units) }
    check.reading?.let { CuesSection(it) }
    MeasuredSection(shown, state.units)
    if (check.photos.isNotEmpty()) PhotosSection(check, state, onUnlock)
    ActionsSection(check, state, onEvent)
    QuietText(
        stringResource(R.string.progress_wellness),
        Modifier.padding(horizontal = KhepriTheme.spacing.lg),
    )
}

@Composable
private fun FiguresSection(check: ProgressCheck, units: StatsUnits) {
    val composition = check.composition ?: return
    val figures = composition.figures(units)
    if (figures.isEmpty()) return
    GroupedSection(
        Modifier.testTag("progress-figures"),
        footer = if (composition.bmiBand == null) null else stringResource(R.string.progress_bmi_note),
    ) {
        figures.forEach { figure -> GroupedRow { FigureTile(figure) } }
    }
}

/** What the photos showed, folded away until it is asked for. */
@Composable
private fun CuesSection(reading: PhotoReading) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    GroupedSection {
        NavigationRow(
            stringResource(R.string.progress_cues),
            onClick = { isOpen = !isOpen },
            icon = painterResource(if (isOpen) R.drawable.ic_remove else R.drawable.ic_add),
            chevron = false,
            modifier = Modifier.testTag("progress-cues"),
        )
        if (isOpen) {
            GroupedRow(merged = false) {
                Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
                    reading.cues.forEach { BodyText(it) }
                    if (reading.doubts.isNotEmpty()) {
                        QuietText(stringResource(R.string.progress_cues_uncertain))
                        reading.doubts.forEach { BodyText(it) }
                    }
                    reading.lighting?.let { BodyText(stringResource(it.label)) }
                    val range = reading.range.percentText(appLocale())
                    QuietText(stringResource(R.string.progress_cues_by, reading.provider, range))
                }
            }
        }
    }
}

@Composable
private fun MeasuredSection(shown: ShownCheck, units: StatsUnits) {
    val readings = shown.check.readings(shown.older, units)
    if (readings.isEmpty()) return
    GroupedSection(Modifier.testTag("progress-measured"), header = stringResource(R.string.progress_measured)) {
        readings.forEach { reading ->
            GroupedRow {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                    BodyText(stringResource(reading.measure.label), quiet = true)
                    val value = reading.measure.text(reading.value, units)
                    BodyText(listOfNotNull(value, reading.note()).joinToString(" "))
                }
            }
        }
    }
}

@Composable
private fun PhotosSection(check: ProgressCheck, state: CheckResultUiState, onUnlock: () -> Unit) {
    GroupedSection(Modifier.testTag("progress-photos"), header = stringResource(R.string.photos)) {
        LockedPhotosRow(state.gate, onUnlock)
        if (state.gate.isOpen) {
            ControlRow {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                ) {
                    Pose.entries.forEach { pose -> KeptPhoto(pose, check, state.photos) }
                }
            }
        }
    }
}

@Composable
private fun KeptPhoto(pose: Pose, check: ProgressCheck, photos: Map<String, ImageBitmap>) {
    val photo = check.photos[pose] ?: return
    val size = if (isLargeText()) Modifier.size(180.dp, 240.dp) else Modifier.size(96.dp, 128.dp)
    PhotoFrame(photos[photo.mediaId], stringResource(pose.label), size)
}

@Composable
private fun ActionsSection(check: ProgressCheck, state: CheckResultUiState, onEvent: (CheckResultEvent) -> Unit) {
    val draft = stringResource(R.string.progress_coach_draft, abbreviatedDate(check.measuredOn, appLocale()))
    GroupedSection {
        NavigationRow(
            stringResource(R.string.progress_coach),
            onClick = { onEvent(CheckResultEvent.AskCoach(draft)) },
            icon = painterResource(ProgressR.drawable.ic_coach),
            modifier = Modifier.testTag("progress-ask-coach"),
        )
        NavigationRow(
            stringResource(R.string.delete),
            onClick = { onEvent(CheckResultEvent.AskToDelete(open = true)) },
            icon = painterResource(R.drawable.ic_delete),
            chevron = false,
            tint = KhepriTheme.colors.destructive,
            iconTint = KhepriTheme.colors.destructive,
            enabled = !state.isDeleting,
            modifier = Modifier.busy(state.isDeleting).testTag("progress-result-delete"),
        )
        state.error?.let { ControlRow { ErrorLine(it, "progress-error") } }
    }
}

@Preview
@Composable
private fun CheckResultPreview() {
    KhepriTheme { CheckResultContent(previewResult, onEvent = {}, onUnlock = {}) }
}
