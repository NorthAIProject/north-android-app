package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.busy
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Reading
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** One saved check: its date, its numbers against the check before, and its photos. */
@Composable
internal fun CheckRow(
    check: ProgressCheck,
    readings: List<Reading>,
    state: ProgressCheckUiState,
    onEvent: (ProgressCheckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val send by rememberUpdatedState(onEvent)
    LaunchedEffect(check) { if (check.photos.isNotEmpty()) send(ProgressCheckEvent.Seen(check)) }
    val date = abbreviatedDate(check.measuredOn, appLocale())
    val isPending = CheckPart.Check(check.id) in state.pending
    ActionRow(
        date,
        listOf(
            RowAction(
                stringResource(R.string.delete),
                R.drawable.ic_delete,
                "progress-delete",
                destructive = true,
            ) {
                onEvent(ProgressCheckEvent.Show(CheckOverlay.Delete(check.id)))
            }
        ),
        "progress-check-${check.id}",
        modifier.busy(isPending),
        enabled = !isPending,
        onClick = { onEvent(ProgressCheckEvent.Open(check.id)) },
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            Heading(date, check.assisted)
            val fat = check.composition?.bodyFat
            if (fat != null || readings.isNotEmpty()) Readings(fat?.range, readings, state.units)
            if (check.photos.isNotEmpty()) Photos(check, state.photos)
        }
    }
}

@Composable
private fun Heading(date: String, assisted: Boolean) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(date, style = MaterialTheme.typography.titleMedium)
        if (assisted) {
            QuietText(
                stringResource(R.string.estimated_then_confirmed),
                Modifier.border(1.dp, KhepriTheme.colors.border, CircleShape)
                    .padding(horizontal = KhepriTheme.spacing.sm, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun Readings(fat: Span?, readings: List<Reading>, units: StatsUnits) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        if (fat != null) Chip(stringResource(R.string.progress_trend_fat), fat.percentText(appLocale()))
        readings.forEach { reading ->
            Chip(stringResource(reading.measure.label), reading.measure.text(reading.value, units), reading.note())
        }
    }
}

/** How a number moved, or that it was not read that day. */
@Composable
internal fun Reading.note(): String? =
    if (carried) stringResource(R.string.last_known) else change?.let { changeText(it) }

/** "Waist 84 cm −1.5" in one text, so a long one wraps. */
@Composable
private fun Chip(label: String, value: String, note: String? = null) {
    val quiet =
        MaterialTheme.typography.bodySmall.toSpanStyle().merge(SpanStyle(color = KhepriTheme.colors.mutedForeground))
    Text(
        buildAnnotatedString {
            withStyle(quiet) { append(label) }
            append(" $value")
            if (note != null) withStyle(quiet) { append(" $note") }
        },
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        modifier =
            Modifier.background(KhepriTheme.colors.muted, RoundedCornerShape(KhepriTheme.radii.small))
                .padding(horizontal = KhepriTheme.spacing.sm, vertical = KhepriTheme.spacing.xs),
    )
}

@Composable
private fun Photos(check: ProgressCheck, photos: Map<String, ImageBitmap>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Pose.entries.forEach { pose ->
            check.photos[pose]?.let { photo ->
                PhotoFrame(photos[photo.mediaId], stringResource(pose.label), Modifier.size(60.dp, 80.dp))
            }
        }
    }
}

/** A private photo filling its frame, which stays empty until there is one. */
@Composable
internal fun PhotoFrame(photo: ImageBitmap?, name: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(KhepriTheme.radii.small)).background(KhepriTheme.colors.muted).semantics {
            contentDescription = name
            role = Role.Image
        }
    ) {
        if (photo != null) {
            Image(photo, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
