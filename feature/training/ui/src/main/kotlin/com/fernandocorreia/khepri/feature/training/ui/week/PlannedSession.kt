package com.fernandocorreia.khepri.feature.training.ui.week

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.SessionChoice
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR
import com.fernandocorreia.khepri.feature.training.ui.components.weekdayName

/** A day of the week being made: what it trains, picked from every saved plan or left to the plan's next session. */
@Composable
internal fun PlannedSession(
    session: WeekSession,
    pinned: SessionChoice?,
    plans: List<PlanSummary>,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    onPick: (SessionChoice?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekday = weekdayName(session.weekday, appLocale())
    if (session.completed) {
        Trained(weekday, session.focus, modifier)
    } else {
        // It names the session only while the day has it: pinned to another, what would come next is not known.
        val rotation =
            if (pinned == null) stringResource(R.string.next_in_your_plan_x, session.focus)
            else stringResource(R.string.next_in_your_plan)
        val choices = plans.flatMap { plan ->
            plan.days.mapIndexed { index, day -> SessionChoice(plan.id, index) to "${plan.name} · ${day.focus}" }
        }
        MenuRow<SessionChoice?>(
            weekday,
            if (pinned == null) rotation else "${session.planName} · ${session.focus}",
            listOf(null to rotation) + choices,
            pinned,
            open,
            onOpen = { onOpen(true) },
            onDismiss = { onOpen(false) },
            onPick = onPick,
            tag = "session-${session.weekday.lowercase()}",
            modifier = modifier,
        )
    }
}

@Composable
private fun Trained(weekday: String, focus: String, modifier: Modifier = Modifier) {
    val isStacked = isLargeText()
    GroupedRow(modifier) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(weekday, style = MaterialTheme.typography.bodyLarge)
            if (isStacked) Focus(focus)
        }
        Icon(
            painterResource(TrainingR.drawable.ic_check_circle),
            contentDescription = stringResource(R.string.completed),
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.size(20.dp),
        )
        if (!isStacked) Focus(focus)
    }
}

@Composable
private fun Focus(focus: String) {
    Text(focus, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.mutedForeground)
}
