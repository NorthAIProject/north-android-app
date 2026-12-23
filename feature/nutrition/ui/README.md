# :feature:nutrition:ui

More's Nutrition section and its sheets.

- `root/`: the section's frame and which part of it is open. `today/`: what was eaten against the goal. `ingredients/`:
  every food, and a new one of the person's own. `log/`: the sheet that logs a food or a meal of a plan.
- `plans/`: the meal plans, and `newplan/` the sheet that makes one. `plan/`: one plan, its days, meals and options.
  `portion/`, `daytarget/` and `plansettings/` are the sheets over it. A write the server refuses for going over a day's
  target is held by `PlanEditing` in the page or sheet that made it, which asks and sends the same write again.
- `goal/`: Body & Goal. `BodyEdits` keeps what was typed over what is saved, so what was left alone is sent as the
  server has it, not as it reads in pounds.
- `speak/`: a meal in a sentence, read into foods to check and add in one batch.
- `components/`: `ActionRow` is a row with things to do to it (its button, touch and hold, a swipe for the destructive
  one). `IngredientSearch` searches as the person types, for every list of foods.

A write that fails says so over what is on screen. Spec: `docs/feature-specs/nutrition.md`.
