package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/**
 * iOS `OptionalScalePicker`: a 1-to-5 scale that may stay unanswered. Nothing is picked until a number is tapped, and
 * Clear (tagged `<tag>-clear`) takes the answer back.
 */
@Composable
fun OptionalScale(title: String, value: Int?, onChange: (Int?) -> Unit, tag: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (value != null) {
                TextButton(onClick = { onChange(null) }, modifier = Modifier.testTag("$tag-clear")) {
                    Text(stringResource(R.string.clear), color = KhepriTheme.colors.signal)
                }
            }
        }
        ScaleRow(title, value, onPick = onChange, tag = tag)
    }
}

@Preview
@Composable
private fun OptionalScalePreview() {
    KhepriTheme { OptionalScale("Stress", value = null, onChange = {}, tag = "check-in-stress") }
}
