# :feature:planimport:domain

Importing a workout or meal plan from a file or photo. Pure Kotlin.

- `model/`: the drafts under review (`WorkoutDraft`, `MealDraft`) with the edits a person makes (`WorkoutEdit`,
  `MealEdit`). Each row carries its own id, never sent, so an answer from the server lands on the rows on screen.
  Changing an exercise's name clears its `catalogSlug`. `PlanDrafts` is what one file held, `inOrder(expecting)` the
  order it is reviewed in. `MealSave` is saved, over the target, or refused with a corrected draft.
- `usecase/`: `ReadPlan` (10 MB limit; a camera picture is deleted after), `TakePlanPhoto`, `SaveWorkoutPlan`,
  `PreviewMealPlan` and `SaveMealPlan`. Saves run through `AccountWrites`; `BackgroundGrace` covers a read and a save
  when the app is left.
- `SavedPlans`: what this session imported, for the confirmation on the two stand-in roots. Memory only, cleared at
  sign-out. It goes when the Training and Nutrition screens are built.

Spec: `docs/feature-specs/planimport.md`.
