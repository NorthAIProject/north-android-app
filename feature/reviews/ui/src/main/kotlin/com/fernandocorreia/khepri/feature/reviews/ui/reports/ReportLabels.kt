package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.completeDate
import com.fernandocorreia.khepri.core.ui.daySpan
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportKind
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR

internal val ReportKind.label: Int
    @StringRes
    get() =
        when (this) {
            ReportKind.Weekly -> R.string.weekly_report
            ReportKind.Briefing -> R.string.morning_briefing
        }

internal val ReportKind.icon: Int
    @DrawableRes
    get() =
        when (this) {
            ReportKind.Weekly -> ReviewsR.drawable.ic_calendar
            ReportKind.Briefing -> ReviewsR.drawable.ic_daylight
        }

/** The days it is about; a briefing is about one. */
@Composable
internal fun periodOf(report: ReportSummary): String =
    if (report.from == report.until) completeDate(report.from, appLocale())
    else daySpan(report.from, report.until, appLocale())
