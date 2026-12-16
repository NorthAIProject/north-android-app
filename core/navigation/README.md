# :core:navigation

`AppDestination` and `DeepLinkParser` (a port of iOS `AppRouter.destination(for:)`), route keys, the pure
`NavPlanner`, the `Navigator` command queue, and `NavigationState`: the per-tab stacks and ViewModel stores, held in an
activity-scoped ViewModel above the phase switch. See `docs/design.md` section 8.

A `Sheet` route shows through `BottomSheetSceneStrategy`: a full-height `ModalBottomSheet` on the screens' background,
with `testTagsAsResourceId` and the pane title its entry registers (`screen<T>(sheetTitle = ...)`), that slides away
before it leaves when popped by state (`OverlayScene.onRemove` with `hideFully`, which outlasts a drag, scrim tap or
Back on the way). A dismiss during that slide pops nothing more, and the same sheet opened again mid-slide comes back
up. `Navigator.close(route)` pops only that route, if it is on top of the selected tab (a sheet's Done). Sheets are
not saved across process death and a tab that is left drops its sheet, except one holding a form
(`Sheet.survivesProcessDeath`, only `CheckInFlow`), which waits on its tab.
