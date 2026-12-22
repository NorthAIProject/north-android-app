# :feature:planimport:ui

The import sheet (`Sheet.PlanImport(expecting)`), opened from any screen, and a stand-in for two roots nobody has built.

- `sheet/`: `PlanImportViewModel` with `PendingCapture` (the camera's uri, kept through process death) and `MealTotals`
  (asks for new totals after an edit that moves one). While a file is read, a draft is reviewed or a plan is saved the
  sheet is held (`HoldSheet`): no swipe, and Back asks before it drops a draft.
- `source/`: Files, Photo Library, Take Photo. `TakeGrantedPicture` starts the camera app; no camera permission.
- `workout/`, `meal/`: the two reviews. `components/`: their shared fields.
- `root/`: `PlanRootScreen`, the Training tab root and the Nutrition section root **until their lanes build them**. To
  take one over, delete its line in `PlanImportEntries` and supply the root from the new feature; open the import with
  `Navigator.push(Sheet.PlanImport(PlanKind.Workout))` (or `Meal`). When both are gone, delete `root/` and `SavedPlans`.

Spec: `docs/feature-specs/planimport.md`.
