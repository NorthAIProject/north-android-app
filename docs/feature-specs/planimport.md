# Feature spec: planimport

> Modules `:feature:planimport:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before changing it; they are the specification.

## What it does

One flow for any plan. A file or photo is sent once (`POST /plans/import/parse?expect=workout|meal`, 300 s, multipart) and every plan found in it is reviewed and saved in turn, the expected kind first; either can be skipped while the other waits. Notes above the review say that there are two plans, that the plan is not the kind the screen was about, or why the second could not be read (`unread`).

- **API:** `parsePlanImport`, `commitWorkoutImport`, `previewMealImport`, `commitMealImport`. The older per-kind parse endpoints are not used.
- **Sources:** Files, Photo Library, Take Photo. Photos go up as JPEG, longest side 2400 px, quality 0.85. 10 MB limit.
- **Workout:** changing an exercise's name clears its `catalogSlug`. Every day needs its own weekday before Save.
- **Meal:** an edit that moves a total asks for new totals. A plan over its target is saved only once confirmed (`confirmOverage`), and never in easy mode. A 422 carries a corrected draft, which replaces the one on screen.
- **Entry:** the Training tab and the Nutrition section (`khepri://nutrition`) are stand-in screens of this module until their lanes build them (`feature/planimport/ui/README.md`).

## Not built

- "Build with AI" (`MealGenerateForm.swift`, `generateMealPlan`): goes with the Nutrition lane.
- `import_partial`: the server sends it only from the Hevy lift import, not from a plan import. It goes with that import.

## Where it differs from iOS

- Back on a draft asks before dropping it, and the sheet cannot be swiped away then. Cancel drops it at once, as on iOS.
- Rows are deleted with a button, not a swipe. From font scale 1.5 paired fields stack.
- Typed grams and carb share ask for new totals 500 ms after the last key; a cleared one is worked out again when the field is left.
- The 422's corrected draft is used as it is; iOS asks for a preview again.
- A foreground service keeps the read and the save alive when the app is left, for about three minutes (Android's limit for a short service). A read that takes longer can be cut off; the person picks the file again.
- A draft is not kept through process death (nor on iOS). A photo being taken is.
- A saved plan is confirmed by name on the stand-in screen, since no screen shows the plan yet.

## iOS source files

| File |
|---|
| `K/khepri/Features/PlanImport/CameraCapture.swift` |
| `K/khepri/Features/PlanImport/EditableMealDraft.swift` |
| `K/khepri/Features/PlanImport/EditableWorkoutDraft.swift` |
| `K/khepri/Features/PlanImport/Error+ImportMessage.swift` |
| `K/khepri/Features/PlanImport/ImportFile.swift` |
| `K/khepri/Features/PlanImport/ImportLabeledField.swift` |
| `K/khepri/Features/PlanImport/ImportProgressOverlay.swift` |
| `K/khepri/Features/PlanImport/ImportSourcePicker.swift` |
| `K/khepri/Features/PlanImport/MealGenerateForm.swift` (not built) |
| `K/khepri/Features/PlanImport/MealImportDaySection.swift` |
| `K/khepri/Features/PlanImport/MealImportDayTotals.swift` |
| `K/khepri/Features/PlanImport/MealImportFoodRow.swift` |
| `K/khepri/Features/PlanImport/MealImportReview.swift` |
| `K/khepri/Features/PlanImport/MealImportSettingsSection.swift` |
| `K/khepri/Features/PlanImport/MealImportSheet.swift` |
| `K/khepri/Features/PlanImport/PlanImportService.swift` |
| `K/khepri/Features/PlanImport/PlanImportServicing.swift` |
| `K/khepri/Features/PlanImport/PlanImportSheet.swift` |
| `K/khepri/Features/PlanImport/WorkoutImportDaySection.swift` |
| `K/khepri/Features/PlanImport/WorkoutImportExerciseRow.swift` |
| `K/khepri/Features/PlanImport/WorkoutImportReview.swift` |
| `K/khepri/Features/PlanImport/WorkoutImportSheet.swift` |

Callers: `K/khepri/Features/Training/TrainingScreen.swift`, `K/khepri/Features/Nutrition/`. Tests: `K/khepriTests/PlanImportTests.swift`.

## Done when

- Every screen above exists with loading, content, empty and failed states. Done (there is no empty state: a file without a plan is refused).
- The iOS tests named above are ported. Done; the photo ones are in `:core:network` (`ContentPickedFilesTest`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT. Done.
- Strings exist in en, es, pt-PT, pt-BR. Done.
- A Maestro flow covers the main path, and the rows in `docs/parity-checklist.md` are ticked. Open, see below.

## Open

- The Maestro flow `plan-import` is written but has not run on a device, nor have the camera and photo picker.
