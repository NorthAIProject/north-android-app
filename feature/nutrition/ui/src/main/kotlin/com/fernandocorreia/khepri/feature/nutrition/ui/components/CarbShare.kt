package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.StepperRow
import com.fernandocorreia.khepri.feature.nutrition.domain.model.CarbTypes

/** The share of the target's carbs a custom plan takes. */
@Composable
internal fun CarbShare(percent: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    StepperRow(
        stringResource(R.string.x_x_of_your_carbs, percent),
        percent,
        CarbTypes.CUSTOM_SHARES,
        onChange,
        tag = "carb-share",
        modifier = modifier,
        step = CarbTypes.CUSTOM_STEP,
        enabled = enabled,
    )
}

@Preview
@Composable
private fun CarbSharePreview() {
    KhepriTheme { CarbShare(CarbTypes.CUSTOM_USUAL, onChange = {}) }
}
