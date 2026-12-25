package com.fernandocorreia.khepri.feature.reviews.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportStatus
import com.fernandocorreia.khepri.feature.reviews.domain.model.ReportSummary
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR
import java.time.Instant

/** One report. It opens unless it is still being written. */
@Composable
internal fun ReportRow(report: ReportSummary, now: Instant, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    GroupedRow(
        modifier.testTag("report-${report.id}"),
        onClick = onOpen,
        enabled = report.status != ReportStatus.BeingWritten,
    ) {
        Box(
            Modifier.size(36.dp)
                .background(
                    KhepriTheme.colors.agent.copy(alpha = TINT),
                    RoundedCornerShape(KhepriTheme.radii.small),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(report.kind.icon), null, Modifier.size(20.dp), KhepriTheme.colors.agent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Eyebrow(stringResource(report.kind.label), Modifier.weight(1f, fill = false))
                if (report.archived) ArchivedMark()
            }
            Text(
                report.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Standing(report, now)
        }
    }
}

/** The archived list holds the others too. As tall as the words beside it, at any text size. */
@Composable
private fun ArchivedMark() {
    val size = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.fontSize.toDp() }
    Icon(
        painterResource(ReviewsR.drawable.ic_archive),
        stringResource(R.string.archived),
        Modifier.size(size),
        KhepriTheme.colors.mutedForeground,
    )
}

/** Where the coach is with it. */
@Composable
internal fun Standing(report: ReportSummary, now: Instant, modifier: Modifier = Modifier) {
    when (report.status) {
        ReportStatus.BeingWritten ->
            Row(
                modifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    Modifier.size(12.dp).clearAndSetSemantics {},
                    color = KhepriTheme.colors.mutedForeground,
                    strokeWidth = 1.5.dp,
                )
                Detail(stringResource(R.string.being_written))
            }
        ReportStatus.Failed -> Detail(stringResource(R.string.could_not_be_written), modifier, KhepriTheme.colors.ember)
        ReportStatus.Ready -> report.writtenAt?.let { Detail(relativeTime(it, now, appLocale()), modifier) }
    }
}

@Composable
private fun Detail(text: String, modifier: Modifier = Modifier, color: Color = KhepriTheme.colors.mutedForeground) {
    Text(text, modifier, color, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Normal)
}

private const val TINT = 0.12f
