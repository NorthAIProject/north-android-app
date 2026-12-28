# :feature:friends:ui

Screens, ViewModels, UiState, navigation entries (`FriendsEntries`).

- `friends/`: the Friends section of More. The overview decides whether the page is there; the feed and the switches fail
  on their own. `LineSender` is one field with its button, `SharingSwitches` saves the switches in the order they flip.
- `leaderboard/`: `Route.Leaderboard`. Boards are kept by kind, so a slow answer never shows as another board.
- `profile/`, `workout/`: `Route.Profile`, `Route.ProfileWorkouts`, `Route.ProfileWorkout`.
- `awards/`: More's `awards` section and `Route.ProfileAwards`. `AwardDetailSheet` belongs to the screen it opens over.
- `components/`: a person's row, a workout card and its words.
- `navigation/PendingInvite`: redeems an invite link. `SessionLifecycle` (`:app`) builds it at launch, since a link can be
  tapped before there is an account.

Spec: `docs/feature-specs/friends.md`.
