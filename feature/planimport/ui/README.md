# :feature:planimport:ui

Two sheets, opened from any screen with `Navigator.push`: the import (`Sheet.PlanImport(expecting)`) and Build with AI
(`Sheet.BuildMealPlan`). Both end in the same review, `PlanReview`.

- `sheet/`: `PlanImportViewModel` with `PendingCapture` (the camera's uri, kept through process death) and `MealTotals`
  (asks for new totals after an edit that moves one). While a file is read, a draft is reviewed or a plan is saved the
  sheet is held (`HoldSheet`): no swipe, and Back asks before it drops a draft.
- `generate/`: Build with AI, the form a meal plan is made from; its answers come back the next time.
- `source/`: Files, Photo Library, Take Photo. `TakeGrantedPicture` starts the camera app; no camera permission.
- `workout/`, `meal/`: the two reviews. `components/`: their shared fields.

Spec: `docs/feature-specs/planimport.md`.
