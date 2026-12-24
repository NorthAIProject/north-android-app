package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR

/**
 * iOS `NudgesBellButton`: the coach's notes that something needs the person. The screen is resumed when it opens, when
 * the app comes back to the front, and when a sheet over it has closed, so the count is read again each time.
 */
@Composable
internal fun NudgesBell(modifier: Modifier = Modifier, viewModel: BellViewModel = hiltViewModel()) {
    val unread by viewModel.unread.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.read()
        onPauseOrDispose {}
    }
    BellButton(unread, viewModel::open, modifier)
}

@Composable
internal fun BellButton(unread: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label =
        if (unread > 0) stringResource(R.string.notifications_x_unread, unread)
        else stringResource(R.string.notifications)
    IconButton(onClick = onOpen, modifier = modifier.testTag("day-nudges")) {
        Box {
            Icon(painterResource(TodayR.drawable.ic_bell), label)
            if (unread > 0) {
                Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(KhepriTheme.colors.signal, CircleShape))
            }
        }
    }
}

@Preview
@Composable
private fun BellButtonPreview() {
    KhepriTheme { BellButton(unread = 3, onOpen = {}) }
}
