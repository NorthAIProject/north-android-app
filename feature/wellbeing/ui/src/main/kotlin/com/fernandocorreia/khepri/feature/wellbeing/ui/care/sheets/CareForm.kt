package com.fernandocorreia.khepri.feature.wellbeing.ui.care.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SheetHeader
import com.fernandocorreia.khepri.core.ui.SheetSave
import com.fernandocorreia.khepri.core.ui.WeekdayChips
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.calendarWeek
import java.time.DayOfWeek

/** Cancel, the title and Save over a form that scrolls. */
@Composable
internal fun FormSheet(
    title: String,
    save: FormSave,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().imePadding().testTag(tag)) {
        SheetHeader(
            title,
            onCancel = onCancel,
            canCancel = !save.running,
            confirm = { SheetSave(save.running, save.canSave, onSave) },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(KhepriTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        ) {
            save.error?.let { ErrorLine(it, "$tag-error") }
            content()
        }
    }
}

/** The days a habit or a reminder is for. */
@Composable
internal fun DaysSection(days: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    GroupedSection(modifier, header = stringResource(R.string.days_2)) {
        ControlRow { WeekdayChips(days, onToggle, order = calendarWeek(appLocale())) }
    }
}

internal fun Set<DayOfWeek>.toggled(day: DayOfWeek): Set<DayOfWeek> = if (day in this) this - day else this + day
