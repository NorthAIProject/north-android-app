# :core:navigation

`AppDestination` and `DeepLinkParser` (a port of iOS `AppRouter.destination(for:)`), route keys, the pure
`NavPlanner`, the `Navigator` command queue, and `NavigationState`: the per-tab stacks and ViewModel stores, held in an
activity-scoped ViewModel above the phase switch. See `docs/design.md` section 8.

A `Sheet` route shows through `BottomSheetSceneStrategy`: a full-height `ModalBottomSheet` on the screens' background,
with `testTagsAsResourceId`, that slides away before it leaves when popped by state (`OverlayScene.onRemove`). Sheets
are not saved across process death, except one holding a form (`Sheet.survivesProcessDeath`, only `CheckInFlow`).
