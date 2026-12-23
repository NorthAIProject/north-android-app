package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SaveButton

/** What confirms a sheet: [label], or a spinner while it is being saved. */
@Composable
internal fun SheetSave(
    saving: Boolean,
    enabled: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.save),
) {
    if (saving) {
        val spoken = stringResource(R.string.saving)
        CircularProgressIndicator(
            modifier.padding(12.dp).size(24.dp).semantics { contentDescription = spoken },
            color = KhepriTheme.colors.signal,
        )
    } else {
        SaveButton(onSave, enabled = enabled, modifier = modifier, label = label)
    }
}

@Preview
@Composable
private fun SheetSavePreview() {
    KhepriTheme { SheetSave(saving = false, enabled = true, onSave = {}) }
}
