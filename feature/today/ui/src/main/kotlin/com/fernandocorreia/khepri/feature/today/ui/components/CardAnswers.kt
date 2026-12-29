package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText

/** A card's answers, the first one prominent. Two sit side by side; more, or large text, go under one another. */
@Composable
internal fun CardAnswers(answers: List<CardAnswer>, enabled: Boolean, modifier: Modifier = Modifier) {
    val first = answers.firstOrNull() ?: return
    val rest = answers.drop(1)
    val isLarge = isLargeText()
    if (rest.size == 1 && !isLarge) {
        Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            ProminentButton(first.title, first.onClick, Modifier.weight(1f).testTag(first.tag), enabled)
            QuietAnswers(rest, enabled)
        }
        return
    }
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        ProminentButton(first.title, first.onClick, Modifier.testTag(first.tag), enabled)
        if (isLarge) rest.forEach { QuietAnswer(it, enabled, Modifier.fillMaxWidth()) }
        else if (rest.isNotEmpty())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { QuietAnswers(rest, enabled) }
    }
}

@Composable
private fun RowScope.QuietAnswers(answers: List<CardAnswer>, enabled: Boolean) {
    answers.forEach { QuietAnswer(it, enabled, Modifier.weight(1f)) }
}

@Composable
internal fun QuietAnswer(answer: CardAnswer, enabled: Boolean, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = answer.onClick,
        modifier = modifier.heightIn(min = 50.dp).testTag(answer.tag),
        enabled = enabled,
        shape = RoundedCornerShape(KhepriTheme.radii.control),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(answer.title, textAlign = TextAlign.Center)
    }
}

/** What came of an answer, with a check. */
@Composable
internal fun CheckedLine(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { 16.sp.toDp() }),
            tint = KhepriTheme.colors.mutedForeground,
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}
