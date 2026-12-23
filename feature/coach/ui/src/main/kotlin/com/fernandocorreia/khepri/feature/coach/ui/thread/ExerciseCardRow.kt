package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.ui.ExerciseArt
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.muscleSummary
import com.fernandocorreia.khepri.core.ui.slugName
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/** The exercise a reply is about, under it: a figure, its name and the muscles it works; a tap opens the full card. */
@Composable
internal fun ExerciseCardRow(slug: String, card: ExerciseCard?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val found = (card as? ExerciseCard.Found)?.exercise
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(KhepriTheme.radii.medium))
                .background(KhepriTheme.colors.muted)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(12.dp)
                .testTag("exercise-$slug"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            ExerciseArt(found?.art)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                found?.name ?: slugName(slug),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = KhepriTheme.colors.foreground,
            )
            when {
                found != null ->
                    Text(
                        muscleSummary(found),
                        style = MaterialTheme.typography.bodySmall,
                        color = KhepriTheme.colors.mutedForeground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                card == null ->
                    Text(
                        stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = KhepriTheme.colors.mutedForeground,
                    )
            }
        }
        Icon(
            painterResource(CoachR.drawable.ic_chevron_right),
            contentDescription = null,
            tint = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Preview
@Composable
private fun ExerciseCardRowPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExerciseCardRow(
                "push-up",
                ExerciseCard.Found(ExerciseDetail("push-up", "Push-Up", listOf("chest"), listOf("triceps"))),
                onOpen = {},
            )
            ExerciseCardRow("goblet-squat", null, onOpen = {})
            ExerciseCardRow("goblet-squat", ExerciseCard.Plain, onOpen = {})
        }
    }
}
