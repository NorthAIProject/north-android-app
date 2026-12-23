package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.timeOfDay
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.R as CheckInsR
import java.time.ZoneId

/**
 * iOS `CheckInSummary`: the day's [title], the two numbers, stress and sleep when given, the words, the goal, the tags,
 * and when and where it was filed ("08:15 · iPhone · edited 21:40"), its times in [zone], the app clock's.
 */
@Composable
fun CheckInSummary(
    checkIn: SavedCheckIn,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.today),
) {
    val muted = KhepriTheme.colors.mutedForeground
    val body = MaterialTheme.typography.bodyMedium
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm, Alignment.Start),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.mood_x_energy_x, checkIn.mood, checkIn.energy), style = body, color = muted)
        }
        extras(checkIn)?.let { Text(it, style = body, color = muted) }
        if (checkIn.wins.isNotEmpty()) Text(checkIn.wins, style = body)
        if (checkIn.challenges.isNotEmpty()) Text(checkIn.challenges, style = body, color = muted)
        if (checkIn.notes.isNotEmpty()) Text(checkIn.notes, style = body, color = muted)
        checkIn.relatedGoalTitle?.takeIf { it.isNotEmpty() }?.let { IconLine(CheckInsR.drawable.ic_goal, it) }
        if (checkIn.tags.isNotEmpty()) TagChips(checkIn.tags, Modifier.padding(top = 2.dp))
        IconLine(sourceIcon(checkIn.source), provenance(checkIn, zone))
    }
}

/** A caption led by an icon that grows with the text. */
@Composable
private fun IconLine(@DrawableRes icon: Int, text: String) {
    val muted = KhepriTheme.colors.mutedForeground
    val style = MaterialTheme.typography.labelMedium
    val iconSize = with(LocalDensity.current) { style.fontSize.toDp() }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = muted, modifier = Modifier.size(iconSize))
        Text(text, style = style, color = muted)
    }
}

@Composable
@ReadOnlyComposable
private fun extras(checkIn: SavedCheckIn): String? =
    listOfNotNull(
            checkIn.stress?.let { stringResource(R.string.stress_x, it) },
            checkIn.sleepQuality?.let { stringResource(R.string.sleep_x, it) },
        )
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")

@Composable
private fun provenance(checkIn: SavedCheckIn, zone: ZoneId): String {
    val parts = mutableListOf(timeOfDay(checkIn.createdAt, zone), stringResource(sourceLabel(checkIn.source)))
    if (checkIn.wasEdited) parts += stringResource(R.string.edited_x, timeOfDay(checkIn.updatedAt, zone))
    return parts.joinToString(" · ")
}

/** iOS `CheckInSource.label`: the sources this build knows by name, the rest "Elsewhere". */
@StringRes
internal fun sourceLabel(source: String): Int =
    when (source) {
        "ios" -> R.string.iphone
        "android" -> R.string.check_in_source_android
        "web" -> R.string.web
        "siri" -> R.string.siri
        "coach" -> R.string.coach
        "mcp" -> R.string.agent
        "capture" -> R.string.capture
        "widget" -> R.string.widget
        "notification" -> R.string.notification
        else -> R.string.elsewhere
    }

/** iOS `CheckInSource.systemImage`, with Material shapes; widget, notification and unknown sources share one. */
@DrawableRes
internal fun sourceIcon(source: String): Int =
    when (source) {
        "ios",
        "android" -> CheckInsR.drawable.ic_source_phone
        "web" -> CheckInsR.drawable.ic_source_web
        "siri" -> CheckInsR.drawable.ic_source_voice
        "coach" -> CheckInsR.drawable.ic_source_coach
        "mcp" -> CheckInsR.drawable.ic_source_agent
        "capture" -> CheckInsR.drawable.ic_source_capture
        else -> CheckInsR.drawable.ic_source_other
    }
