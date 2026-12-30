package com.fernandocorreia.khepri.feature.settings.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SectionTopBar
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.openOrIgnore
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceSetting
import com.fernandocorreia.khepri.feature.settings.ui.R as SettingsR
import com.fernandocorreia.khepri.feature.settings.ui.edit.ErrorLine
import com.fernandocorreia.khepri.feature.settings.ui.edit.settingsText

/**
 * Settings' root (iOS `SettingsScreen`), pushed on More: Account, Coach, Connections and App, then Sign Out with the
 * version under it. [onOpen] pushes a page.
 */
@Composable
internal fun SettingsScreen(
    onOpen: (Route) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val destination =
        rememberLauncherForActivityResult(CreateDocument("application/zip")) { picked ->
            if (picked != null) viewModel.onEvent(SettingsEvent.Export(picked.toString()))
        }
    SettingsContent(
        state = state,
        onEvent = viewModel::onEvent,
        onOpen = onOpen,
        onExport = { destination.launch(EXPORT_NAME) },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
    onOpen: (Route) -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("settings-screen"),
        containerColor = KhepriTheme.colors.background,
        topBar = { SectionTopBar(stringResource(R.string.settings), onBack = onBack) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            GroupedSection { AccountRow(state.account, onOpen) }
            CoachSection(onOpen)
            ConnectionsSection(onOpen)
            AppSection(state, onEvent, onOpen, onExport)
            GroupedSection(footer = stringResource(R.string.version_x, state.version)) {
                NavigationRow(
                    label = stringResource(R.string.sign_out),
                    onClick = { onEvent(SettingsEvent.AskSignOut) },
                    chevron = false,
                    tint = KhepriTheme.colors.destructive,
                    modifier = Modifier.testTag("sign-out"),
                )
                NavigationRow(
                    label = stringResource(R.string.delete_account),
                    onClick = { onOpen(Sheet.DeleteAccount) },
                    chevron = false,
                    tint = KhepriTheme.colors.destructive,
                    modifier = Modifier.testTag("delete-account"),
                )
            }
        }
    }
    if (state.confirmingSignOut) {
        SignOutDialog(
            onConfirm = { onEvent(SettingsEvent.SignOut) },
            onDismiss = { onEvent(SettingsEvent.CancelSignOut) },
        )
    }
}

@Composable
private fun CoachSection(onOpen: (Route) -> Unit) {
    GroupedSection(header = stringResource(R.string.coach)) {
        Page(SettingsPageId.CoachingStyle, R.string.coaching_style, SettingsR.drawable.ic_coaching_style, onOpen)
        Page(SettingsPageId.AiProvider, R.string.ai_provider, SettingsR.drawable.ic_ai_provider, onOpen)
        NavigationRow(
            label = stringResource(R.string.ai_data_sharing),
            onClick = { onOpen(Route.AiDataSharing) },
            icon = painterResource(SettingsR.drawable.ic_ai_data_sharing),
            modifier = Modifier.testTag("settings-row-ai-data-sharing"),
        )
    }
}

/** Health Connect stands where iOS has Apple Health. */
@Composable
private fun ConnectionsSection(onOpen: (Route) -> Unit) {
    GroupedSection(header = stringResource(R.string.connections)) {
        Page(SettingsPageId.HealthConnect, R.string.health_connect, R.drawable.ic_health, onOpen)
        Page(SettingsPageId.Strava, R.string.strava, SettingsR.drawable.ic_strava, onOpen)
        NavigationRow(
            label = stringResource(R.string.connect_your_ai_assistant),
            detail = stringResource(R.string.ask_your_ai_assistant_about_your_goals),
            onClick = { onOpen(Route.SettingsPage(SettingsPageId.Assistants)) },
            icon = painterResource(SettingsR.drawable.ic_assistants),
            modifier = Modifier.testTag("settings-row-assistants"),
        )
        Page(SettingsPageId.Telegram, R.string.telegram, SettingsR.drawable.ic_telegram, onOpen)
        Page(SettingsPageId.Calendar, R.string.calendar, SettingsR.drawable.ic_calendar, onOpen)
    }
}

@Composable
private fun AppSection(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
    onOpen: (Route) -> Unit,
    onExport: () -> Unit,
) {
    val links = LocalUriHandler.current
    GroupedSection(header = stringResource(R.string.app)) {
        Page(SettingsPageId.Language, R.string.language, SettingsR.drawable.ic_language, onOpen)
        AppearanceRow(state.appearance, onEvent)
        Page(SettingsPageId.Notifications, R.string.notifications, SettingsR.drawable.ic_notifications, onOpen)
        Page(SettingsPageId.Units, R.string.units, SettingsR.drawable.ic_units, onOpen)
        Page(SettingsPageId.Diets, R.string.diets, SettingsR.drawable.ic_diets, onOpen)
        NavigationRow(
            label = stringResource(R.string.body_goal),
            onClick = { onOpen(Route.BodyAndGoal) },
            icon = painterResource(SettingsR.drawable.ic_body_goal),
            modifier = Modifier.testTag("settings-row-body-goal"),
        )
        ExportRow(state.export, onExport)
        if (state.export is ExportState.Failed) {
            ErrorLine(state.export.error.settingsText(), Modifier.testTag("export-error"), key = state.export)
        }
        NavigationRow(
            label = stringResource(R.string.show_me_around),
            onClick = { onEvent(SettingsEvent.ShowMeAround) },
            icon = painterResource(SettingsR.drawable.ic_show_me_around),
            chevron = false,
            modifier = Modifier.testTag("show-me-around"),
        )
        if (state.askToRate != null) {
            SwitchRow(
                label = stringResource(R.string.ask_me_to_rate_rumosol),
                checked = state.askToRate,
                onCheckedChange = { onEvent(SettingsEvent.AskToRate(it)) },
                icon = painterResource(SettingsR.drawable.ic_rate),
                modifier = Modifier.testTag("ask-to-rate"),
            )
        }
        NavigationRow(
            label = stringResource(R.string.join_us_on_discord),
            onClick = { links.openOrIgnore(DISCORD) },
            icon = painterResource(SettingsR.drawable.ic_discord),
            chevron = false,
            modifier = Modifier.testTag("settings-row-discord"),
        )
        Page(SettingsPageId.Acknowledgements, R.string.acknowledgements, SettingsR.drawable.ic_acknowledgements, onOpen)
    }
}

/**
 * iOS `ExportRow`, except that the place is picked first and the zip goes straight there: iOS prepares it, then offers
 * the share sheet.
 */
@Composable
private fun ExportRow(state: ExportState, onExport: () -> Unit) {
    val running = state is ExportState.Running
    NavigationRow(
        label = stringResource(if (running) R.string.preparing else R.string.export_my_data),
        onClick = onExport,
        icon = painterResource(SettingsR.drawable.ic_export),
        detail = if (state is ExportState.Saved) stringResource(R.string.your_export_is_saved) else null,
        chevron = false,
        enabled = !running,
        modifier = Modifier.testTag("export").semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** iOS `AppearancePicker`: a choice draws at once; if the account did not take it, the reason stays under the row. */
@Composable
private fun AppearanceRow(state: AppearanceState, onEvent: (SettingsEvent) -> Unit) {
    val options = APPEARANCES.map { (setting, label) -> setting to stringResource(label) }
    MenuRow(
        label = stringResource(R.string.appearance),
        value = options.firstOrNull { it.first == state.chosen }?.second.orEmpty(),
        options = options,
        chosen = state.chosen,
        open = state.open,
        onOpen = { onEvent(SettingsEvent.OpenAppearance) },
        onDismiss = { onEvent(SettingsEvent.CloseAppearance) },
        onPick = { onEvent(SettingsEvent.ChooseAppearance(it)) },
        tag = "appearance",
        icon = painterResource(SettingsR.drawable.ic_appearance),
    )
    if (state.error != null) {
        ErrorLine(
            stringResource(R.string.saved_on_this_phone_but_not_to_your_account, state.error.settingsText()),
            Modifier.testTag("appearance-error"),
            key = state.error,
        )
    }
}

private val APPEARANCES =
    listOf(
        AppearanceSetting.System to R.string.system,
        AppearanceSetting.Light to R.string.light,
        AppearanceSetting.Dark to R.string.dark,
    )

@Composable
private fun Page(page: SettingsPageId, title: Int, icon: Int, onOpen: (Route) -> Unit) {
    NavigationRow(
        label = stringResource(title),
        onClick = { onOpen(Route.SettingsPage(page)) },
        icon = painterResource(icon),
        modifier = Modifier.testTag("settings-row-${page.tag}"),
    )
}

/** iOS shows the name with the email beside it; here the email sits under the name, so a long one never crowds it. */
@Composable
private fun AccountRow(account: AccountLine?, onOpen: (Route) -> Unit) {
    NavigationRow(
        label = account?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.account),
        onClick = { onOpen(Route.SettingsPage(SettingsPageId.Account)) },
        icon = painterResource(SettingsR.drawable.ic_account),
        detail = account?.email,
        modifier = Modifier.testTag("settings-row-${SettingsPageId.Account.tag}"),
    )
}

/** `CoachingStyle` → `coaching-style`. */
internal val SettingsPageId.tag: String
    get() = name.replace(Regex("(?<=[a-z])(?=[A-Z])"), "-").lowercase()

@Composable
private fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        // A dialog is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(stringResource(R.string.sign_out_of_rumosol)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("sign-out-confirm")) {
                Text(stringResource(R.string.sign_out), color = KhepriTheme.colors.destructive)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = KhepriTheme.colors.card,
    )
}

/** iOS's file name; the person can change it as they pick the place. */
private const val EXPORT_NAME = "khepri-export.zip"
private const val DISCORD = "https://discord.gg/FHHhFUk9e"

@Preview
@Composable
private fun SettingsPreview() {
    KhepriTheme {
        SettingsContent(
            SettingsUiState("0.1.0 (1)", AccountLine("Ana Moreira", "ana.moreira@example.com"), askToRate = true),
            onEvent = {},
            onOpen = {},
            onExport = {},
            onBack = {},
        )
    }
}
