package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.Haptic
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.core.ui.perform
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR

/** The active goals, dragged into order by a handle. TalkBack moves one with an action instead. */
@Composable
internal fun GoalOrderStep(
    goals: List<RankedGoal>,
    onEvent: (WeeklyReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (goals.isEmpty()) {
        NoGoals(modifier)
        return
    }
    val rows = rememberLazyListState()
    val view = LocalView.current
    val still = LocalReduceMotion.current
    val drag =
        rememberRowDrag(rows) { key, under ->
            view.perform(Haptic.Selection)
            onEvent(WeeklyReviewEvent.Move(key as String, goals.indexOfFirst { it.id == under.key }))
        }
    LazyColumn(
        modifier.fillMaxSize().testTag("weekly-goals"),
        state = rows,
        contentPadding = PaddingValues(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        itemsIndexed(goals, key = { _, goal -> goal.id }, contentType = { _, _ -> RowDrag.ROW }) { place, goal ->
            // The held row is placed by the finger; animating its place as well would leave it behind.
            val placed = if (drag.held == goal.id || still) Modifier else Modifier.animateItem()
            GoalRow(goal, place, goals.lastIndex, drag, onEvent, placed.draggedBy(drag, goal.id))
        }
        item {
            Text(
                stringResource(R.string.drag_to_put_the_most_important_first),
                Modifier.padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
                KhepriTheme.colors.mutedForeground,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun GoalRow(
    goal: RankedGoal,
    place: Int,
    last: Int,
    drag: RowDrag,
    onEvent: (WeeklyReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val moves = buildList {
        if (place > 0)
            add(moveAction(stringResource(R.string.move_up)) { onEvent(WeeklyReviewEvent.Move(goal.id, place - 1)) })
        if (place < last)
            add(moveAction(stringResource(R.string.move_down)) { onEvent(WeeklyReviewEvent.Move(goal.id, place + 1)) })
    }
    val isHeld = drag.held == goal.id
    Row(
        modifier
            .fillMaxWidth()
            .clip(if (isHeld) groupedShape(0, 0) else groupedShape(place, last))
            .background(if (isHeld) KhepriTheme.colors.secondary else KhepriTheme.colors.card)
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) { customActions = moves }
            .testTag("weekly-goal-$place"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            goal.title,
            Modifier.weight(1f).padding(start = KhepriTheme.spacing.lg, top = 12.dp, bottom = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        Box(
            Modifier.dragHandle(drag, goal.id).size(56.dp).testTag("weekly-goal-$place-handle"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(ReviewsR.drawable.ic_drag),
                contentDescription = null,
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
    }
}

private fun moveAction(label: String, move: () -> Unit) =
    CustomAccessibilityAction(label) {
        move()
        true
    }

@Composable
private fun NoGoals(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(KhepriTheme.spacing.xxl).testTag("weekly-no-goals"),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.no_active_goals),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.nothing_to_put_in_order_this_week),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}
