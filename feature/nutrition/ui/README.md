# :feature:nutrition:ui

More's Nutrition section and its sheets.

- `root/`: the section's frame and which part of it is open. `today/`: what was eaten against the goal. `ingredients/`:
  every food, and a new one of the person's own. `log/`: the sheet that logs a food or a meal of a plan.
- `components/`: `ActionRow` is a row with things to do to it (its button, touch and hold, a swipe for the destructive
  one). `IngredientSearch` searches as the person types, for every list of foods.

A write that fails says so over what is on screen. Spec: `docs/feature-specs/nutrition.md`.
