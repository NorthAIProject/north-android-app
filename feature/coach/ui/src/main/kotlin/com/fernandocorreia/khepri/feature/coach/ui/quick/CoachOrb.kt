package com.fernandocorreia.khepri.feature.coach.ui.quick

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriEmblem
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R

private val OrbSize = 60.dp
private const val PRESSED_SCALE = 0.92f
private const val RING_ALPHA = 0.6f

/**
 * Khepri's mark floating over Today (iOS `CoachOrb`). A tap opens the Coach tab; a hold opens the quick coach, after
 * the system's own long-press delay and haptic. TalkBack offers the hold as "Ask your coach".
 */
@Composable
internal fun CoachOrb(hint: Boolean, onTap: () -> Unit, onHold: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hint) {
            Text(
                stringResource(R.string.hold_to_ask),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = KhepriTheme.colors.foreground,
                // The orb's own long-press label says it to TalkBack.
                modifier =
                    Modifier.clearAndSetSemantics {}
                        .background(KhepriTheme.colors.card, CircleShape)
                        .border(1.dp, KhepriTheme.colors.border, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Mark(onTap, onHold)
    }
}

@Composable
private fun Mark(onTap: () -> Unit, onHold: () -> Unit, modifier: Modifier = Modifier) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val shrunk = pressed && !LocalReduceMotion.current
    val scale by
        animateFloatAsState(
            if (shrunk) PRESSED_SCALE else 1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        )
    val name = stringResource(R.string.coach)
    Box(
        modifier =
            modifier
                .scale(scale)
                .size(OrbSize)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(KhepriTheme.colors.card)
                .border(1.5.dp, KhepriTheme.colors.agent.copy(alpha = RING_ALPHA), CircleShape)
                .combinedClickable(
                    interactionSource = touches,
                    indication = ripple(color = LocalContentColor.current),
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.ask_your_coach),
                    onLongClick = onHold,
                    onClick = onTap,
                )
                .semantics { contentDescription = name }
                .testTag("coach-orb"),
        contentAlignment = Alignment.Center,
    ) {
        // The mark carries fixed brand colour; never tint it.
        KhepriEmblem(size = OrbSize - 20.dp)
    }
}

@Preview
@Composable
private fun CoachOrbPreview() {
    KhepriTheme { CoachOrb(hint = true, onTap = {}, onHold = {}) }
}
