# :feature:settings:ui

The More tab's root and Settings, installed by `SettingsEntries`.

`MoreScreen` (`EntryInstaller.roots[More]`): the rows of `MoreGroups` in iOS order, each one button for TalkBack,
opening its section, Plan the Week, Horizon or Settings; the Crews row carries an unread badge read as part of the row.
The tab tapped again scrolls back to the top. `SettingsScreen` (`Route.Settings`, pushed over what More shows; also
`khepri://settings`): the account row (name, or "Account", with the email under it, from `/settings/profile`, reloaded
on `DataScope.Profile`), Coach, Connections and App rows pushing `Route.SettingsPage` or another feature's route
(`Route.AiDataSharing`, `Route.BodyAndGoal`), Show Me Around (restarts the tour and returns to More's root), "Ask me to rate Khepri" (`ReviewPrompter`'s switch, this
device's), Discord,
and Sign Out with iOS's confirmation (kept across process death) over the version.

Settings' own pages are drawn through `EntryInstaller.settingsPages`; pages not built yet land on the placeholder.
Each page edits one card through `EditableCard` (holding an `Editable`, iOS `Editable`: the person's copy, the server's,
the last error; one load at a time, never one older than an edit; text typed during a save stays) inside
`EditablePage` (spinner, "Could not load" with Try Again, the content, the error row, Save in the top bar while there
is a change). `AccountPage` (name, read-only email, time zone with "Use This Phone's (zone)" from the app's clock) and
`CoachingStylePage` (three presets shown in the app's language, the person's own words, four tones) save from the top
bar; their unsaved edits survive process death. A tone this build does not know is shown unpicked: Coaching Style keeps
Save off until one is picked, and Account says so up front with a link there and reloads when the profile changes. `UnitsPage` and `DietsPage` save as they
change through `EditableCard.change`: one save at a time on the account's scope, the latest copy sent, a refused save
put back. `NotificationsPage` saves from the top bar: switches, hour and stats-digest menus (`MenuRow`, `HourRow`),
quiet hours through Material's time dialog (`ClockTime` turns "22:00" into a time and back), photo steppers; a reload
keeps unsaved edits, and a digest cadence this build does not know keeps Save off. `DeleteAccountSheet`
(`Sheet.DeleteAccount`) takes the account's email typed as the confirmation, ignoring case and surrounding spaces, and
signs out once the server deletes it. `AcknowledgementsPage` credits the body figure. `AiProviderPage`
shows the key in use (provider, key hint, model, coach tools Supported, Not supported or Checking, the last problem)
with Change Key and Use Khepri's Providers, Khepri's providers with Use My Own Key, or that the server cannot store
keys. `AiKeySheet` (`Sheet.AiKey`) picks a provider, takes the key masked, an optional model and, for a provider that
needs its own gateway, its base URL; the key lives only in its ViewModel, never in `SavedStateHandle`, so the sheet is
not restored after process death. `AssistantsPage` lists the agents connected over MCP (revoke from each row's menu),
opens `NewAgentSheet` (`Sheet.NewAgent(kind)`: a name and a kind, then the token, held open until it is copied) and
`AgentActivityPage`, and shows the connector URL and the message for an assistant that takes a key (copy, share).
`TelegramPage` links Telegram with a one-time code and reloads when it comes back to the front; `CalendarPage` connects
an MCP calendar with an optional token. `StravaPage` signs in through `rememberSignInTab` (`:core:ui`) and hears how it
ended from there or from `ScreenAsk.StravaReturned`, the `khepri://fitness/strava` link. AI Data Sharing is drawn by
`:feature:auth:ui`. Spec:
`docs/feature-specs/settings.md`. iOS: `K/khepri/Features/Settings/MoreScreen.swift`,
`SettingsScreen.swift`.
