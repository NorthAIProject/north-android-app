# :feature:settings:ui

The More tab's root and Settings, installed by `SettingsEntries`.

`MoreScreen` (`EntryInstaller.roots[More]`): the rows of `MoreGroups` in iOS order, each one button for TalkBack,
opening its section, Plan the Week, Horizon or Settings; the Crews row carries an unread badge read as part of the row.
The tab tapped again scrolls back to the top. `SettingsScreen` (`Route.Settings`, pushed over what More shows; also
`khepri://settings`): the account row (name, or "Account", with the email under it, from `/settings/profile`, reloaded
on `DataScope.Profile`), Coach, Connections and App rows pushing `Route.SettingsPage` or another feature's route
(`Route.AiDataSharing`, `Route.BodyAndGoal`), Show Me Around (restarts the tour and returns to More's root), Discord,
and Sign Out with iOS's confirmation (kept across process death) over the version.

Settings' own pages are drawn through `EntryInstaller.settingsPages`; pages not built yet land on the placeholder.
Each page edits one card through `Editable` (iOS `Editable`: the person's copy, the server's, the last error) inside
`EditablePage` (spinner, "Could not load" with Try Again, the content, the error row, Save in the top bar while there
is a change). `AccountPage` (name, read-only email, time zone with "Use This Phone's (zone)" from the app's clock) and
`CoachingStylePage` (three presets shown in the app's language, the person's own words, four tones) save from the top
bar; their unsaved edits survive process death. A tone this build does not know is shown unpicked: Coaching Style keeps
Save off until one is picked, and Account's save says to pick one there. `UnitsPage` and `DietsPage` save as they
change through `SaveAsChanged`: one save at a time, the latest copy sent, a refused save put back. Spec: `docs/feature-specs/settings.md`. iOS: `K/khepri/Features/Settings/MoreScreen.swift`,
`SettingsScreen.swift`.
