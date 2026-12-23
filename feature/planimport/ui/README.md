# :feature:planimport:ui

The import sheet (`Sheet.PlanImport(expecting)`), opened from any screen, and a stand-in for a section nobody has built.

- `sheet/`: `PlanImportViewModel` with `PendingCapture` (the camera's uri, kept through process death) and `MealTotals`
  (asks for new totals after an edit that moves one). While a file is read, a draft is reviewed or a plan is saved the
  sheet is held (`HoldSheet`): no swipe, and Back asks before it drops a draft.
- `source/`: Files, Photo Library, Take Photo. `TakeGrantedPicture` starts the camera app; no camera permission.
- `workout/`, `meal/`: the two reviews. `components/`: their shared fields.
- `root/`: `PlanRootScreen`, the Nutrition section root **until its lane builds it**. To take it over, delete `sections`
  in `PlanImportEntries`, `root/` and `SavedPlans`, and supply the section from the new feature; open the import with
  `Navigator.push(Sheet.PlanImport(PlanKind.Meal))`.

Spec: `docs/feature-specs/planimport.md`.
