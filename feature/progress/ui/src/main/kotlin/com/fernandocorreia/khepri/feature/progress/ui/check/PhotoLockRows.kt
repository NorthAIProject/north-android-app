package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR

/** Kept photos are there and not shown; a tap asks who this is. Nothing while the lock is open. */
@Composable
internal fun LockedPhotosRow(gate: PhotoGate, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    if (gate.isOpen) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        NavigationRow(
            stringResource(R.string.progress_lock_show),
            onClick = onUnlock,
            icon = painterResource(ProgressR.drawable.ic_lock),
            detail = stringResource(R.string.progress_locked),
            chevron = false,
            tint = KhepriTheme.colors.signal,
            modifier = Modifier.testTag("progress-unlock"),
        )
        LockFailed(gate)
    }
}

/** The setting. It needs no proof to switch on; to switch off, whoever holds the phone is asked. */
@Composable
internal fun PhotoLockSwitch(
    gate: PhotoGate,
    hasScreenLock: Boolean,
    onSwitch: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SwitchRow(
        stringResource(R.string.progress_lock),
        checked = gate.isOn && hasScreenLock,
        onCheckedChange = onSwitch,
        detail = stringResource(if (hasScreenLock) R.string.progress_lock_help else R.string.progress_lock_none),
        enabled = hasScreenLock,
        modifier = modifier.testTag("progress-lock"),
    )
}

@Composable
private fun LockFailed(gate: PhotoGate) {
    if (!gate.hasFailed) return
    ControlRow {
        IconLine(
            stringResource(R.string.progress_lock_failed),
            R.drawable.ic_error,
            KhepriTheme.colors.destructive,
            Modifier.testTag("progress-unlock-failed").semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
