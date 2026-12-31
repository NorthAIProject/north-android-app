package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

/**
 * A logged moment as iOS draws it: the kind's icon and colour, the title, and the detail under it on a tinted pill. The
 * title and the detail each take up to two lines (iOS one), so large text still reads.
 */
@Composable
internal fun EntryPill(entry: TimelineEntry, modifier: Modifier = Modifier) {
    val color = kindColor(entry.kind)
    val shape = RoundedCornerShape(KhepriTheme.radii.control)
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(color.copy(alpha = FILL_ALPHA), shape)
            .border(BorderStroke(1.dp, color.copy(alpha = EDGE_ALPHA)), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(kindIcon(entry.kind)),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            entry.detail?.takeIf { it.isNotEmpty() }?.let { Quiet(it, small = true, lines = 2) }
        }
    }
}

/** iOS `DayMath.kindColor`. */
@Composable
internal fun kindColor(kind: String): Color {
    val colors = KhepriTheme.colors
    return when (kind) {
        "food",
        "fasting" -> colors.dayFood
        "hydration" -> colors.dayWater
        "sleep" -> colors.daySleep
        "activity" -> colors.train
        "checkin",
        "habit" -> colors.ember
        "journal" -> colors.agent
        "caffeine" -> colors.dayCaffeine
        "supplement" -> colors.dayProtein
        else -> colors.signal
    }
}

/** iOS `DayMath.kindSymbol`, as Material shapes in place of SF Symbols. */
@DrawableRes
internal fun kindIcon(kind: String): Int =
    when (kind) {
        "food" -> TodayR.drawable.ic_food
        "hydration" -> TodayR.drawable.ic_water
        "sleep" -> TodayR.drawable.ic_sleep
        "activity" -> R.drawable.ic_run
        "checkin" -> TodayR.drawable.ic_mood
        "habit" -> TodayR.drawable.ic_check_in_done
        "journal" -> TodayR.drawable.ic_journal
        "goal",
        "goal-note" -> TodayR.drawable.ic_flag
        "caffeine" -> TodayR.drawable.ic_coffee
        "supplement" -> TodayR.drawable.ic_pill
        "fasting" -> TodayR.drawable.ic_fast
        else -> TodayR.drawable.ic_dot
    }

/** iOS `DayMath.Band.color`. */
@Composable
internal fun bandColor(kind: BandKind): Color =
    when (kind) {
        BandKind.Sleep -> KhepriTheme.colors.daySleep
        BandKind.Fast -> KhepriTheme.colors.dayFood
    }

/** [bandColor] as small text. */
@Composable
internal fun bandTextColor(kind: BandKind): Color =
    when (kind) {
        BandKind.Sleep -> KhepriTheme.colors.daySleepText
        BandKind.Fast -> KhepriTheme.colors.dayFoodText
    }

private const val FILL_ALPHA = 0.12f
private const val EDGE_ALPHA = 0.22f
