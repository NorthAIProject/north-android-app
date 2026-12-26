# :feature:friends:domain

Models, repository interfaces, use cases. Pure Kotlin.

- `SocialOverview`, `Sharing`, `FeedItem`: the Friends section. `Sharing.xp` and `.awards` are null on a server that does
  not know them, and are then not sent.
- `XpSummary`, `Level`, `Board`, `Leaderboard`. `Board.needs` is the switch that puts you on that board.
- `Profile`, `SharedWorkouts`, `WorkoutCard`, `WorkoutPage`. A card in a list has two exercises; the workout by itself has
  them all.
- Writes go through `SocialWrites` and emit `DataScope.Social`. Kudos do not: only the row that was tapped shows them. A
  switch that flips fast ends on the last tap (`settle`, `:core:common`).

Spec: `docs/feature-specs/friends.md`.
