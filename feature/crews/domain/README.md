# :feature:crews:domain

Models, repository interface, use cases. Pure Kotlin.

- `CrewsUseCases.kt`: `CrewWrites` runs a change so it outlives the screen and tells the other screens (`DataScope.Crews`);
  blocking somebody tells Friends instead. `LookBehindLink` reads the crew behind a join link without joining.
- `CrewName.capped`: the server takes 40 characters and explains a refusal in English only, so the field stops there.

Spec: `docs/feature-specs/crews.md`.
