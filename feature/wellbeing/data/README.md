# :feature:wellbeing:data

DTO mappers, repository implementations, Hilt module. Nothing is cached: the journal is private, and the rest changes
with every tap.

`CareRepositoryImpl` (each change is its own endpoint, and each answers with the page), `JournalRepositoryImpl`, and
`KnowledgeRepositoryImpl`, whose upload goes through `KnowledgeUploadApi` (a multipart form the generated client leaves
out). The server types a file by its extension, so a file whose type the phone does not know goes up under its own name.

Spec: `docs/feature-specs/wellbeing.md`.
