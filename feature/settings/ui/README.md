# :feature:settings:ui

The More tab's root and Settings, installed by `SettingsEntries`.

`MoreScreen` (`EntryInstaller.roots[More]`): the rows of `MoreGroups` in iOS order, each one button for TalkBack,
opening its section, Plan the Week, Horizon or Settings; the Crews row carries an unread badge read as part of the row.
The tab tapped again scrolls back to the top. `SettingsScreen` (`Route.Settings`, pushed over what More shows; also
`khepri://settings`): the account row (name, or "Account", with the email under it, from `/settings/profile`, reloaded
on `DataScope.Profile`), Coach, Connections and App rows pushing `Route.SettingsPage` or another feature's route
(`Route.AiDataSharing`, `Route.BodyAndGoal`), Show Me Around (restarts the tour and returns to More's root), Discord,
and Sign Out with iOS's confirmation (kept across process death) over the version. Pages not built yet land on the
placeholder. Spec: `docs/feature-specs/settings.md`. iOS: `K/khepri/Features/Settings/MoreScreen.swift`,
`SettingsScreen.swift`.
