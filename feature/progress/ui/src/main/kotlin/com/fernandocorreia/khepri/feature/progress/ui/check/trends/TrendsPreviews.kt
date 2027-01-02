@file:Suppress("MagicNumber")

package com.fernandocorreia.khepri.feature.progress.ui.check.trends

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import java.time.LocalDate

private fun check(id: String, date: LocalDate, fat: Span, source: FatSource, pose: PoseState? = null) =
    ProgressCheck(
        id,
        date,
        mapOf(Measure.Weight to 80.0 + fat.middle / 10, Measure.Waist to 70.0 + fat.middle),
        pose = pose,
        composition = BodyComposition(bodyFat = BodyFat(fat, source), leanKg = Span(64.0, 68.0)),
        basis = source.name,
    )

/** Three checks by tape, two with photos as well, one flexed, and a scan. */
internal val previewTrendsPage =
    TrendsPage(
        checks =
            listOf(
                check("6", LocalDate.of(2026, 11, 15), Span(14.0, 18.0), FatSource.Hybrid),
                check("5", LocalDate.of(2026, 11, 8), Span(12.0, 16.0), FatSource.Hybrid, PoseState.Flexed),
                check("4", LocalDate.of(2026, 10, 18), Span(15.0, 19.0), FatSource.Hybrid, PoseState.Relaxed),
                check("3", LocalDate.of(2026, 9, 20), Span(16.0, 23.0), FatSource.Tape),
                check("2", LocalDate.of(2026, 8, 23), Span(17.0, 24.0), FatSource.Tape),
                check("1", LocalDate.of(2026, 7, 26), Span(18.0, 25.0), FatSource.Tape),
            ),
        scans = listOf(BodyScan("scan", LocalDate.of(2026, 10, 2), ScanMethod.Dexa, 18.4)),
    )

internal val previewTrends = TrendsUiState(LocalDate.of(2026, 11, 19), PageState(Loadable.Content(previewTrendsPage)))
