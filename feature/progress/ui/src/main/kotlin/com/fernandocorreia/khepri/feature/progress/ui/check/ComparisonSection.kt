package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/**
 * What a model saw change between the first check and the latest, labelled as an observation, and the way to ask for
 * it. Nothing is sent until the person asks. Without anyone to read the photos, only what was seen before is here.
 */
@Composable
internal fun ComparisonSection(
    checks: ProgressChecks,
    state: ProgressCheckUiState,
    onEvent: (ProgressCheckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val comparison = checks.comparison
    val reader = state.reader?.takeIf { checks.canCompare }
    if (comparison == null && reader == null) return
    val locale = appLocale()
    GroupedSection(
        modifier,
        header = stringResource(R.string.first_and_latest_compared),
        footer =
            comparison?.let {
                stringResource(R.string.x_x_5, abbreviatedDate(it.from, locale), abbreviatedDate(it.to, locale))
            } ?: stringResource(R.string.you_have_two_checks_with_photos_compare),
    ) {
        if (comparison != null) ComparisonRow(comparison)
        RefusalRow(state, CheckPart.Comparison)
        if (reader != null) {
            CompareRow(reader, isAgain = comparison != null, CheckPart.Comparison in state.pending, onEvent)
        }
    }
}

@Composable
private fun ComparisonRow(comparison: CheckComparison) {
    GroupedRow(Modifier.testTag("progress-comparison")) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
            QuietText(
                stringResource(R.string.observation_from_photos_not_a, stringResource(comparison.clarity.confidence))
            )
            BodyText(comparison.summary)
            comparison.limits?.let { QuietText(stringResource(R.string.limits_x, it)) }
            QuietText(stringResource(R.string.read_by_x, comparison.provider))
            if (comparison.stale) {
                QuietText(
                    stringResource(R.string.you_have_a_newer_check_since_compare),
                    Modifier.testTag("progress-compare-stale"),
                )
            }
        }
    }
}

/** Says who gets the photos before any is sent. */
@Composable
private fun CompareRow(
    reader: PhotoReader,
    isAgain: Boolean,
    isComparing: Boolean,
    onEvent: (ProgressCheckEvent) -> Unit,
) {
    val sends =
        if (reader.own) R.string.sends_the_front_and_side_photos_of_your
        else R.string.sends_the_front_and_side_photos_of_your_2
    NavigationRow(
        stringResource(
            when {
                isComparing -> R.string.comparing
                isAgain -> R.string.compare_again
                else -> R.string.compare_first_and_latest
            }
        ),
        onClick = { onEvent(ProgressCheckEvent.Compare) },
        icon = painterResource(ProgressR.drawable.ic_compare),
        detail = stringResource(sends, reader.provider),
        chevron = false,
        tint = KhepriTheme.colors.signal,
        enabled = !isComparing,
        modifier = Modifier.testTag("progress-compare"),
    )
}
