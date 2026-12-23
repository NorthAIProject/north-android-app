package com.fernandocorreia.khepri.feature.settings.ui.language

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.settings.domain.language.AccountLanguage
import com.fernandocorreia.khepri.feature.settings.domain.model.Profile
import com.fernandocorreia.khepri.feature.settings.ui.account.previewProfile
import com.fernandocorreia.khepri.feature.settings.ui.edit.ChoiceRow
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage

@Composable
internal fun LanguagePage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LanguageViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LanguageContent(state, viewModel::onEvent, onBack, modifier)
}

/** The account's four languages, each named in itself. One this build does not know marks none. */
@Composable
internal fun LanguageContent(
    state: Editable<Profile>,
    onEvent: (LanguageEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.language),
        editable = state,
        onBack = onBack,
        onRetry = { onEvent(LanguageEvent.Retry) },
        tag = "language-page",
        modifier = modifier,
        onSave = { onEvent(LanguageEvent.Save) },
    ) { profile ->
        GroupedSection(
            Modifier.selectableGroup(),
            footer = stringResource(R.string.the_app_switches_when_you_save),
        ) {
            AccountLanguage.entries.forEach { language ->
                ChoiceRow(
                    label = language.ownName,
                    selected = profile.locale == language.tag,
                    onClick = { onEvent(LanguageEvent.Pick(language)) },
                    modifier = Modifier.testTag("language-${language.tag}"),
                )
            }
        }
    }
}

@Preview
@Composable
private fun LanguagePreview() {
    KhepriTheme { LanguageContent(Editable(previewProfile, previewProfile), onEvent = {}, onBack = {}) }
}
