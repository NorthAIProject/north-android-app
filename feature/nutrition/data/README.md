# :feature:nutrition:data

DTO mappers, repository implementations, Hilt module.

`MemoryPage` holds one answer of the server's in memory only, and keeps a read that began before a write from bringing
the old answer back. A plan's write shows the plan it answers; one that answers without it reads the plan again.

Spec: `docs/feature-specs/nutrition.md`.
