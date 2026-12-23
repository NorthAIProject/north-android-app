package com.fernandocorreia.khepri.feature.training.ui.components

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
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.training.domain.model.WEEKDAYS

/** The seven days as toggles, in week order. One of [locked] stays as it is: it has been trained. */
@Composable
internal fun WeekdayChips(
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    locked: Set<String> = emptySet(),
) {
    Row(modifier.fillMaxWidth().testTag("weekday-chips")) {
        WEEKDAYS.forEach { weekday ->
            Chip(weekday, weekday in selected, weekday !in locked, { onToggle(weekday) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Chip(
    weekday: String,
    isOn: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KhepriTheme.colors
    val locale = appLocale()
    val name = weekdayName(weekday, locale)
    // A letter needs no more room than this, and seven of them have to fit side by side.
    val textScale = LocalDensity.current.fontScale.coerceAtMost(MAX_SCALE) / LocalDensity.current.fontScale
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .toggleable(isOn, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = name }
            .testTag("weekday-${weekday.lowercase()}"),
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

private const val MAX_SCALE = 1.5f
