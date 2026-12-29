package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriEmblem
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.component.ribbonRing
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.ui.R

private const val ENTRY_SCALE = 0.92f

/**
 * iOS `CheckInMomentCard`: the row a new check-in's moment earns at the top of the streak section, Khepri's emblem
 * (standing in for the mascot), the moment's icon, a title and a line, read as one. It grows in once when it appears;
 * with reduce motion it is simply there.
 */
@Composable
fun CheckInCelebration(moment: CheckInMoment, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val shown = remember { MutableTransitionState(reduceMotion).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = shown,
        enter = fadeIn() + scaleIn(initialScale = ENTRY_SCALE),
        modifier = modifier.testTag("check-in-celebration"),
    ) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        ) {
            Box(
                Modifier.size(44.dp).background(KhepriTheme.colors.muted, CircleShape).ribbonRing(),
                contentAlignment = Alignment.Center,
            ) {
                KhepriEmblem(size = 30.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(momentIcon(moment.kind)),
                        contentDescription = null,
                        tint = KhepriTheme.colors.ember,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        moment.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = KhepriTheme.colors.ember,
                    )
                }
                Text(
                    moment.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

/** iOS `CheckInCelebration.symbol(for:)`: a kind this build does not know gets the generic sparkles. */
@DrawableRes
internal fun momentIcon(kind: String): Int =
    when (kind) {
        "streak" -> R.drawable.ic_moment_streak
        "perfect_week" -> R.drawable.ic_moment_perfect_week
        "rest_day_earned" -> R.drawable.ic_moment_rest_day
        "comeback" -> R.drawable.ic_moment_comeback
        else -> R.drawable.ic_moment_other
    }

@Preview
@Composable
private fun CheckInCelebrationPreview() {
    KhepriTheme { SurfaceCard { CheckInCelebration(CheckInMoment("streak", "A full week", "Seven days in a row.")) } }
}
