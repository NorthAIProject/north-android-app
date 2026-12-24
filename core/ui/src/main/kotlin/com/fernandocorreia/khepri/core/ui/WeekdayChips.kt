package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** The seven days as toggles, in [order]. One of [locked] stays as it is. */
@Composable
public fun WeekdayChips(
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
    locked: Set<DayOfWeek> = emptySet(),
    order: List<DayOfWeek> = DayOfWeek.entries,
) {
    Row(modifier.fillMaxWidth().testTag("weekday-chips")) {
        order.forEach { weekday ->
            Chip(weekday, weekday in selected, weekday !in locked, { onToggle(weekday) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Chip(
    weekday: DayOfWeek,
    isOn: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KhepriTheme.colors
    val locale = appLocale()
    val name = weekday.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
    // A letter needs no more room than this, and seven of them have to fit side by side.
    val textScale = LocalDensity.current.fontScale.coerceAtMost(MAX_SCALE) / LocalDensity.current.fontScale
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .toggleable(isOn, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = name }
            .testTag("weekday-${weekday.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.padding(2.dp).size(36.dp).clip(CircleShape).background(if (isOn) colors.signal else colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            val style = MaterialTheme.typography.bodyMedium
            Text(
                weekdayInitial(weekday, locale),
                style = style.copy(fontSize = style.fontSize * textScale, lineHeight = style.lineHeight * textScale),
                fontWeight = FontWeight.SemiBold,
                color = if (isOn) colors.primaryForeground else colors.foreground,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** The letter a calendar heads the day with: "S" for Segunda-feira. */
internal fun weekdayInitial(weekday: DayOfWeek, locale: Locale): String =
    weekday.getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale)

private const val MAX_SCALE = 1.5f

@Preview
@Composable
private fun WeekdayChipsPreview() {
    KhepriTheme { WeekdayChips(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), onToggle = {}) }
}
