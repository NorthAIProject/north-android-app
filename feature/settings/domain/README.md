# :feature:settings:domain

Models, repository interface, use cases. Pure Kotlin.

`Profile` (name, email, time zone, language, coaching style and `CoachingTone`), `Preferences` (`UnitsSystem` and the
defaults sent back as they came), `NotificationSettings` (every field, so a save never resets what it did not change;
the two coach switches are null from a server that predates them), `Diet`, and `CoachingPreset` (the three style
presets with iOS's wire text). Server enums stay open: a value this build does not know reads as `Unknown`, and a card
holding one is not saved (`SettingsRepository` answers `FieldValidation` with `UNKNOWN_VALUE`). `SettingsRepository`;
`LoadProfile`, `LoadPreferences`, `LoadNotificationSettings`, `LoadDiets`; `SaveProfile` and `SavePreferences` emit
`DataScope.Profile`, `SaveDiets` emits `DataScope.Nutrition`, `SaveNotificationSettings` emits nothing (no other
screen shows them), and `DeleteAccount` signs out inside the same write.
`AiSettings` (whether the server can store a key, the providers with their hints and whether one needs its own base
URL, and the key in use by its last characters, its model, its last problem and whether it runs the coach's tools) and
`AiKey` (its `toString` leaves the key out); `AiProviderRepository`; `LoadAiSettings`, and `SaveAiKey` and
`RemoveAiKey` emit `DataScope.Profile`. Agents, Telegram and the calendar (`Connections.kt`): `CreatedAgent` and
`CalendarLink` leave their secrets out of `toString`; `CreateAgent` and `RevokeAgent` emit `DataScope.Profile`, the
Telegram, calendar and Strava writes emit nothing (only their own pages show them). `AssistantSetup` holds the connector message
template, which never carries a key. Spec: `docs/feature-specs/settings.md`.
