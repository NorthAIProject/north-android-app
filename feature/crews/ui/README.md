# :feature:crews:ui

Screens, ViewModels, UiState, navigation entries (`CrewsEntries`).

- `list/`: the Crews section of More, and naming a new one.
- `join/`: `Sheet.JoinCrew`, the question a crew's link asks. iOS joins at once; here the link is only used up by an
  answer, so the sheet cannot be swiped away.
- `space/`: `Route.CrewSpace`, for now the week's challenge: everybody's day, the owner's editor, invite, remove, block,
  leave. The chat is lane E5.
- `components/`: counts in words and the previews' crew.
- `navigation/WaitingCrewLink`: asks again at sign-in about a link nobody answered. `SessionLifecycle` (`:app`) starts it.

Spec: `docs/feature-specs/crews.md`.
