package com.fernandocorreia.khepri.feature.checkins.ui.earlier

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.weekdayAndDate
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import com.fernandocorreia.khepri.feature.checkins.ui.components.CheckInSummary
import com.fernandocorreia.khepri.feature.checkins.ui.components.busy
import com.fernandocorreia.khepri.feature.checkins.ui.today.previewToday
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * iOS's "Earlier": each day before today that has a check-in. Edit is a swipe towards the end and Delete one towards
 * the start; both are in the row's menu. A day in [deleting] waits.
 */
@Composable
internal fun EarlierCheckIns(
    checkIns: List<SavedCheckIn>,
    deleting: Set<String>,
    zone: ZoneId,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(modifier.testTag("check-ins-earlier"), header = stringResource(R.string.earlier)) {
        checkIns.forEach { checkIn ->
            val day = weekdayAndDate(checkIn.date, appLocale())
            val edit =
                RowAction(stringResource(R.string.edit), R.drawable.ic_edit, "check-in-edit-earlier") {
                    onEdit(checkIn.id)
                }
            val delete =
                RowAction(
                    stringResource(R.string.delete),
                    R.drawable.ic_delete,
                    "check-in-delete-earlier",
                    destructive = true,
                ) {
                    onDelete(checkIn.id)
                }
            // An open menu or a half-made swipe stays with its day when another one leaves the list.
            key(checkIn.id) {
                ActionRow(
                    day,
                    listOf(edit, delete),
                    "check-in-${checkIn.date}",
                    Modifier.busy(checkIn.id in deleting),
                    enabled = checkIn.id !in deleting,
                    onSwipeToEnd = edit,
                ) {
                    CheckInSummary(checkIn, zone, Modifier.weight(1f), title = day)
                }
            }
        }
    }
}

@Preview
@Composable
private fun EarlierCheckInsPreview() {
    KhepriTheme { EarlierCheckIns(listOf(previewToday), emptySet(), ZoneOffset.UTC, onEdit = {}, onDelete = {}) }
}
