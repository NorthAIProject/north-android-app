package com.fernandocorreia.khepri.feature.training.ui.muscles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.model.TrainedMuscle
import com.fernandocorreia.khepri.feature.training.ui.components.PageState
import com.fernandocorreia.khepri.feature.training.ui.components.SectionPage
import com.fernandocorreia.khepri.feature.training.ui.components.muscleName
import java.time.LocalDate

@Composable
fun MusclesScreen(viewModel: MusclesViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MusclesContent(state, viewModel::onEvent, modifier)
}

@Composable
internal fun MusclesContent(
    state: PageState<MuscleHeat>,
    onEvent: (MusclesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionPage(
        stringResource(R.string.muscles),
        state,
        onBack = { onEvent(MusclesEvent.Back) },
        onRefresh = { onEvent(MusclesEvent.Refresh) },
        tag = "muscles",
        modifier = modifier,
    ) { heat ->
        GroupedSection(header = stringResource(R.string.last_x_days, heat.days)) {
            heat.muscles.forEach { muscle -> MuscleRow(muscle) { onEvent(MusclesEvent.Open(muscle.id)) } }
        }
    }
}

/** The bar repeats the order of the rows for the eye; TalkBack reads the name and the day. */
@Composable
private fun MuscleRow(muscle: TrainedMuscle, onOpen: () -> Unit) {
    GroupedRow(Modifier.testTag("muscle-${muscle.id}"), onClick = onOpen) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(muscleName(muscle.id), style = MaterialTheme.typography.bodyLarge)
            Text(
                muscle.lastTrainedOn?.let {
                    stringResource(R.string.last_trained_x, dayAndMonth(it, appLocale()))
                } ?: stringResource(R.string.not_trained_yet),
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
            Heat(muscle.intensity)
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun Heat(intensity: Double, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(KhepriTheme.colors.muted)) {
        Box(
            Modifier.fillMaxWidth(intensity.coerceIn(0.0, 1.0).toFloat())
                .height(6.dp)
                .clip(CircleShape)
                .background(KhepriTheme.colors.signal)
        )
    }
}

@Preview
@Composable
private fun MusclesPreview() {
    val heat =
        MuscleHeat(
            7,
            listOf(TrainedMuscle("quads", 0.62, LocalDate.of(2026, 10, 14)), TrainedMuscle("abs", 0.0)),
        )
    KhepriTheme { MusclesContent(PageState(Loadable.Content(heat)), onEvent = {}) }
}
