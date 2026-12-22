package com.fernandocorreia.khepri.feature.settings.ui.connections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.CollectEffects
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.openOrIgnore
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.ui.edit.Editable
import com.fernandocorreia.khepri.feature.settings.ui.edit.EditablePage
import com.fernandocorreia.khepri.feature.settings.ui.edit.InfoLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.ValueRow
import java.time.Instant

@Composable
internal fun TelegramPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TelegramViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val links = LocalUriHandler.current
    CollectEffects(viewModel.effects) { links.openOrIgnore(it) }
    // Back from Telegram: the link has probably just happened.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(TelegramEvent.Resumed)
        onPauseOrDispose {}
    }
    TelegramContent(state, viewModel::onEvent, onBack, modifier)
}

/** Off on a server without a bot; linked, with the bot and the last message; or Link Telegram and the code. */
@Composable
internal fun TelegramContent(
    state: TelegramUiState,
    onEvent: (TelegramEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditablePage(
        title = stringResource(R.string.telegram),
        editable = state.view,
        onBack = onBack,
        onRetry = { onEvent(TelegramEvent.Retry) },
        tag = "telegram-page",
        modifier = modifier,
    ) { view ->
        val settings = view.settings
        val working = state.view.saving
        when {
            !settings.enabled ->
                GroupedSection {
                    InfoLine(
                        stringResource(R.string.telegram_is_not_set_up_on_this_server),
                        muted = true,
                        tag = "telegram-off",
                    )
                }
            settings.linked -> {
                GroupedSection(footer = stringResource(R.string.the_same_coach_the_same_memory_what_you)) {
                    ValueRow(stringResource(R.string.status), stringResource(R.string.linked), tag = "telegram-linked")
                    settings.botUsername?.let { ValueRow(stringResource(R.string.bot), "@$it", tag = "telegram-bot") }
                    settings.lastSeenAt?.let {
                        ValueRow(
                            stringResource(R.string.last_message),
                            relativeTime(it, state.now, appLocale()),
                            tag = "telegram-last-message",
                        )
                    }
                }
                GroupedSection {
                    NavigationRow(
                        stringResource(R.string.disconnect_telegram),
                        onClick = { onEvent(TelegramEvent.Unlink) },
                        enabled = !working,
                        chevron = false,
                        tint = KhepriTheme.colors.destructive,
                        modifier = Modifier.testTag("telegram-disconnect"),
                    )
                }
            }
            else -> {
                val code = view.code
                GroupedSection(footer = footer(code)) {
                    NavigationRow(
                        stringResource(R.string.link_telegram),
                        onClick = { onEvent(TelegramEvent.Link) },
                        enabled = !working,
                        chevron = false,
                        modifier = Modifier.testTag("telegram-link"),
                    )
                    if (code != null) {
                        ValueRow(stringResource(R.string.code), code.code, tag = "telegram-code", selectable = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun footer(code: TelegramCode?): String =
    if (code != null && code.deepLink == null) {
        stringResource(R.string.send_start_x_to_the_bot, code.code)
    } else {
        stringResource(R.string.opens_telegram_with_a_one_time_code_come)
    }

internal val previewTelegram =
    TelegramSettings(
        enabled = true,
        linked = true,
        botUsername = "khepri_bot",
        lastSeenAt = Instant.parse("2026-12-20T09:00:00Z"),
    )

@Preview
@Composable
private fun TelegramPreview() {
    val view = TelegramView(previewTelegram)
    KhepriTheme {
        TelegramContent(
            TelegramUiState(Editable(view, view), Instant.parse("2026-12-20T10:00:00Z")),
            onEvent = {},
            onBack = {},
        )
    }
}
