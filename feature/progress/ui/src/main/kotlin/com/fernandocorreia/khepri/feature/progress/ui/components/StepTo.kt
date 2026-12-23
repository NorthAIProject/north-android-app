package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.feature.progress.ui.R

/** One way to step: null [onStep] when there is nowhere to go. */
internal data class StepTo(val description: String, val onStep: (() -> Unit)?)

/** What is shown between a step back and a step on. TalkBack reads [label] again when it changes. */
@Composable
internal fun Stepper(label: String, back: StepTo, on: StepTo, tag: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        StepButton(back, R.drawable.ic_chevron_left, "$tag-previous")
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        StepButton(on, R.drawable.ic_chevron_right, "$tag-next")
    }
}

@Composable
private fun StepButton(step: StepTo, icon: Int, tag: String) {
    IconButton(onClick = { step.onStep?.invoke() }, enabled = step.onStep != null, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(icon), step.description)
    }
}
