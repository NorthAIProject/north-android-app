# :feature:wellbeing:ui

Three sections of More, supplied by `WellbeingEntries` through `EntryInstaller.sections`, and the sheets and the page
they open.

- `care/`: `CareScreen` with one file per section. A refusal is shown in the section where the change was made. The
  sheets (`Sheet.LogSleep`, `NewHabit`, `NewReminder`) are in `care/sheets`. An answer to a read that began before a
  change is dropped.
- `journal/`: `JournalScreen` and `Sheet.WriteJournal`.
- `knowledge/`: `KnowledgeScreen` (the library, or what a search found), `Sheet.WriteNote` in `note/`, and
  `Route.KnowledgeDocument` in `document/`. `whileBeingRead` reads a page again while the server is still reading, as
  long as the page is in front and for two minutes at most. `DocumentText.pieces()` cuts long blocks, so a file without
  a blank line can be laid out, and the pieces are drawn as one block; `DocumentUiState.leads` is what stands over the text, which a jump to a heading counts.
- `form/`: `FormSheet`, `FormSave` and `LongTextField`, shared by the sheets.

Spec: `docs/feature-specs/wellbeing.md`. iOS: `K/khepri/Features/Care/CareScreen.swift`,
`Mind/JournalScreen.swift`, `Knowledge/KnowledgeScreen.swift`, `Knowledge/KnowledgeDocumentView.swift`,
`Components/MarkdownBlocks.swift`.
