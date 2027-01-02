package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.DateRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NumberProblem
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.layout
import com.fernandocorreia.khepri.feature.progress.domain.model.tapeRange
import com.fernandocorreia.khepri.feature.progress.ui.check.decimals
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.check.percentText
import com.fernandocorreia.khepri.feature.progress.ui.check.text
import com.fernandocorreia.khepri.feature.progress.ui.check.unit
import com.fernandocorreia.khepri.feature.progress.ui.check.withUnit
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText

/** The scale and the tape. Everything is optional, and nothing is asked for before the account's units are known. */
@Composable
internal fun ColumnScope.NumbersStep(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val units = state.units
    ProblemLine(state.problem)
    if (units == null && state.hasNoUnits) {
        val unknown = AppError.Network(interrupted = false)
        return ErrorLine(unknown, "progress-units-error", onRetry = { onEvent(NewCheckEvent.AskUnits) })
    }
    if (units == null) {
        Box(Modifier.fillMaxWidth().padding(KhepriTheme.spacing.xl), Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val layout = state.draft.profile.layout
    GroupedSection {
        DateRow(
            stringResource(R.string.date),
            state.date,
            onOpen = { onEvent(NewCheckEvent.Show(FormOverlay.Calendar)) },
            tag = "progress-date",
        )
        state.dateProblem?.let { problem ->
            ControlRow {
                IconLine(
                    problem,
                    R.drawable.ic_error,
                    KhepriTheme.colors.destructive,
                    Modifier.testTag("progress-date-error"),
                )
            }
        }
        layout.body.forEach { MeasureField(it, units, state, onEvent) }
    }
    EquationSection(state, onEvent)
    GroupedSection(header = stringResource(R.string.measurements)) {
        layout.tape.forEach { MeasureField(it, units, state, onEvent) }
    }
    GroupedSection(footer = stringResource(R.string.progress_more_help)) {
        NavigationRow(
            stringResource(R.string.progress_more),
            onClick = { onEvent(NewCheckEvent.More(!state.isMoreOpen)) },
            icon = painterResource(if (state.isMoreOpen) R.drawable.ic_remove else R.drawable.ic_add),
            chevron = false,
            modifier = Modifier.testTag("progress-more"),
        )
        if (state.isMoreOpen) layout.more.forEach { MeasureField(it, units, state, onEvent) }
    }
    LiveLine(state)
    AgeGateSection(state.person?.ageGate, onOpen = { onEvent(NewCheckEvent.OpenBodyAndGoal) })
    ProminentButton(
        stringResource(R.string.progress_step_next),
        onClick = { onEvent(NewCheckEvent.Go(FormStep.Photos)) },
        modifier = Modifier.testTag("progress-next"),
    )
}

@Composable
private fun EquationSection(state: NewCheckUiState, onEvent: (NewCheckEvent) -> Unit) {
    val chosen = state.draft.profile
    GroupedSection(footer = stringResource(R.string.progress_equation_help)) {
        MenuRow(
            stringResource(R.string.progress_equation),
            stringResource(chosen?.label ?: R.string.choose),
            EquationProfile.entries.map { it to stringResource(it.label) },
            chosen,
            state.overlay == FormOverlay.Equation,
            onOpen = { onEvent(NewCheckEvent.Show(FormOverlay.Equation)) },
            onDismiss = { onEvent(NewCheckEvent.Show(null)) },
            onPick = { onEvent(NewCheckEvent.Equation(it)) },
            tag = "progress-equation",
        )
    }
}

/** One number in the person's unit. What is on file is only a hint: a field left empty was not measured today. */
@Composable
private fun MeasureField(
    measure: Measure,
    units: StatsUnits,
    state: NewCheckUiState,
    onEvent: (NewCheckEvent) -> Unit,
) {
    val onFile =
        when (measure) {
            Measure.Height -> state.person?.heightCm
            Measure.Weight -> state.person?.weightKg
            else -> null
        }
    ControlRow {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
            KhepriTextField(
                value = state.draft.typed[measure].orEmpty(),
                onValueChange = { onEvent(NewCheckEvent.Type(measure, it)) },
                label = withUnit(stringResource(measure.label), measure.unit(units)),
                error = state.fields[measure]?.text(measure, units),
                placeholder = onFile?.let { upToOneDecimal(measure.shown(it, units), appLocale()) },
                keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = state.actionAfter(measure)),
                modifier = Modifier.testTag("progress-${measure.name.lowercase()}"),
            )
            measure.help?.let { QuietText(stringResource(it)) }
            if (onFile != null && state.draft.typed[measure].isNullOrBlank()) {
                val value = measure.text(measure.shown(onFile, units), units)
                QuietText(stringResource(R.string.x_x_4, value, stringResource(R.string.last_known)))
            }
        }
    }
}

/** The keyboard goes on to the next number, and closes after the last one shown. */
private fun NewCheckUiState.actionAfter(measure: Measure): ImeAction {
    val layout = draft.profile.layout
    val last = (if (isMoreOpen) layout.more else layout.tape).lastOrNull()
    return if (measure == last) ImeAction.Done else ImeAction.Next
}

private val Measure.help: Int?
    get() =
        when (this) {
            Measure.Waist -> R.string.progress_m_waist_help
            Measure.NarrowWaist -> R.string.progress_m_waist_narrow_help
            Measure.Neck -> R.string.progress_m_neck_help
            else -> null
        }

@Composable
private fun FieldProblem.text(measure: Measure, units: StatsUnits): String =
    when (this) {
        is FieldProblem.Said -> message
        is FieldProblem.Typed ->
            when (problem) {
                NumberProblem.NotANumber -> stringResource(R.string.progress_error_number)
                NumberProblem.OutOfBounds -> {
                    val bounds = measure.bounds(units)
                    stringResource(
                        R.string.progress_error_range,
                        wholeNumber(bounds.first.toDouble()),
                        wholeNumber(bounds.last.toDouble()),
                    )
                }
            }
    }

/** What the numbers come to so far. The tape's answer is a range here too. */
@Composable
private fun LiveLine(state: NewCheckUiState) {
    val live = state.live
    if (live.isEmpty) return
    val locale = appLocale()
    val parts =
        listOfNotNull(
            live.bmi?.let { stringResource(R.string.x_x_4, stringResource(R.string.progress_bmi), oneDecimal(it)) },
            live.waistToHeight?.let {
                stringResource(R.string.x_x_4, stringResource(R.string.progress_whtr), decimals(it, 2, locale))
            },
            live.tapePct?.let {
                stringResource(R.string.progress_live_tape, tapeRange(it, state.draft.profile).percentText(locale))
            },
        )
    BodyText(
        parts.joinToString(" · "),
        Modifier.padding(horizontal = KhepriTheme.spacing.lg).testTag("progress-live").semantics {
            liveRegion = LiveRegionMode.Polite
        },
    )
}

/** Why there is no body fat for this person, and the way to it when there is one. */
@Composable
internal fun AgeGateSection(gate: AgeGate?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (gate == null) return
    val why = if (gate == AgeGate.Under18) R.string.progress_age_under_18 else R.string.progress_age_birth_date
    GroupedSection(modifier.testTag("progress-age")) {
        GroupedRow {
            IconLine(
                stringResource(why),
                R.drawable.ic_info,
                KhepriTheme.colors.mutedForeground,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (gate == AgeGate.BirthDate) {
            NavigationRow(
                stringResource(R.string.progress_age_birth_date_link),
                onClick = onOpen,
                modifier = Modifier.testTag("progress-age-link"),
            )
        }
    }
}
