package com.fernandocorreia.khepri.feature.today.ui.myday

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.today.domain.model.FastBar
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * iOS `TrendsSection`'s recent fasts: each one's day, a bar of its hours against its target, and the hours, green when
 * it met the target. The day and hours columns are as wide as their widest entry. Each fast is one accessibility
 * element.
 */
@Composable
internal fun RecentFasts(fasts: List<FastBar>, zone: ZoneId, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val dates = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    val days = fasts.map { dates.format(it.startedAt.atZone(zone)) }
    val hours = fasts.map { "${oneDecimal(it.hours)}h" }
    SurfaceCard(modifier.testTag("recent-fasts"), contentPadding = KhepriTheme.spacing.md) {
        FastList(fasts, days, hours)
    }
}

@Composable
private fun FastList(fasts: List<FastBar>, days: List<String>, hours: List<String>, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val dayWidth = columnWidth(days, style)
    val hoursWidth = columnWidth(hours, style)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        Text(
            stringResource(R.string.recent_fasts),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = KhepriTheme.colors.dayFoodText,
        )
        fasts.forEachIndexed { i, fast ->
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    days[i],
                    style = style,
                    color = KhepriTheme.colors.mutedForeground,
                    modifier = Modifier.width(dayWidth),
                )
                FastGauge(fast, Modifier.weight(1f))
                Text(
                    hours[i],
                    style = style,
                    color = if (fast.met) KhepriTheme.colors.success else KhepriTheme.colors.mutedForeground,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(hoursWidth),
                )
            }
        }
    }
}

@Composable
private fun FastGauge(fast: FastBar, modifier: Modifier = Modifier) {
    val fraction = (fast.hours / fast.targetHours.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
    val mark = KhepriTheme.colors.dayFood
    Box(modifier.height(GAUGE_HEIGHT).clip(CircleShape).background(mark.copy(alpha = TRACK_ALPHA))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(mark))
    }
}

private val GAUGE_HEIGHT = 6.dp
private const val TRACK_ALPHA = 0.2f
