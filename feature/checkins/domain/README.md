# :feature:checkins:domain

Models, repository interface, use cases. Pure Kotlin.

`CheckInForm` (what a save sends; `CheckInTags` parses the comma-separated tags as iOS), `SavedCheckIn` with the
celebration a created check-in brings (`CheckInCelebration`, `CheckInMoment`), `CheckInReply` (the coach's note),
`GoalOption`, `CheckInStreak` with its week, and `CheckIns` (today's, the earlier ones and the streak); `CheckInRepository`;
`LoadCheckIns`, `LoadCheckInGoals`, `AskForReply`, and `SaveTodayCheckIn`, `UpdateCheckIn` and `DeleteCheckIn`, which emit
`DataScope.Day`.

`Inbox`, `InboxItem` and `InboxFiling` (where an item goes); `InboxRepository`; `LoadInbox`, `AddToInbox`,
`DismissInboxItem`, and `FileInboxItem`, which emits `DataScope.Goals`, `Knowledge` or `Journal`, by where the item went.

Spec: `docs/feature-specs/checkins.md`.
