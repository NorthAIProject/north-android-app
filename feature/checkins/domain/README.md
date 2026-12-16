# :feature:checkins:domain

Models, repository interface, use cases. Pure Kotlin.

`CheckInForm` (what a save sends; `CheckInTags` parses the comma-separated tags as iOS), `SavedCheckIn` with the
celebration a created check-in brings (`CheckInCelebration`, `CheckInMoment`), `CheckInReply` (the coach's note),
`GoalOption`, `CheckInStreak` and `TodayCheckIns` (today's check-in with the streak); `CheckInRepository`; `LoadTodayCheckIn`, `LoadCheckInGoals`, `AskForReply`, and `SaveTodayCheckIn`,
which emits `DataScope.Day` on success. Spec: `docs/feature-specs/checkins.md`.
