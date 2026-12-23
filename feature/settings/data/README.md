# :feature:settings:data

DTO mappers, repository implementation, Hilt module. Nothing is cached: every page loads its card fresh, as iOS.

`SettingsRepositoryImpl`: `GET`/`PUT /settings/profile` (the save leaves `appearance` out, so the stored choice stays),
`/settings/preferences`, `/settings/notifications` (the save sends every field; the two newer coach switches only when
the server sent them) and `/settings/diets` (the save sends the exact selected ids), and `POST /account/delete` (a
`204`). A tone, units or digest cadence read as `Unknown` cannot be sent back: the save sends nothing and answers
`FieldValidation(UNKNOWN_VALUE)` naming the field.

`AiProviderRepositoryImpl`: `GET`/`PUT`/`DELETE /settings/ai` (the delete is a `204`). The save sends a blank model or
base URL absent, as iOS; the key is sent once and never read back (the server answers only its last characters). Spec: `docs/feature-specs/settings.md`. iOS:
`K/khepri/Features/Settings/SettingsService.swift`.

`AgentsRepositoryImpl` (`/settings/connections`, `/settings/activity`), `TelegramRepositoryImpl` (`/settings/telegram`)
and `CalendarRepositoryImpl` (`/settings/calendar`), mapped in `ConnectionMappers.kt`; `StravaRepositoryImpl`
(`/fitness/strava`, `StravaMappers.kt`) refuses a sign-in address that is not `https`. Nothing is stored. An agent of a
kind this build does not know is never sent; a calendar's blank token is sent absent.
