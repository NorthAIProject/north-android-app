# :feature:planimport:data

`PlanImportRepositoryImpl` over the generated clients and `PlanUploadApi`, the multipart parse call (300 s, listed in
`longOperations`). The file is streamed from its uri by `PickedFileBodies` (`:core:network`). A meal plan refused with a
422 carries the server's corrected draft in its body; the repository reads it into `MealSave.Refused`. Nothing is cached.

Spec: `docs/feature-specs/planimport.md`.
