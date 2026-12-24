# :feature:wellbeing:domain

Models, repository interfaces, use cases. Pure Kotlin.

- **Care:** `Care` (water, last night, habits, reminders, the week) and `CareChange`, everything that can be done to it;
  `LoadCare` and `ChangeCare`. A change answers with the whole page, so `ChangeCare` makes one at a time, and emits
  `DataScope.Day`.
- **Mind:** `Journal`, its entries and `MoodTrend`; `LoadJournal`, and `WriteJournalEntry`, which emits
  `DataScope.Journal`.
- **Knowledge:** `Library`, `LibraryDocument`, `DocumentText`, `SearchHit`; `LoadLibrary`, `SearchLibrary`,
  `LoadDocument`; `AddNote`, `AddFile` (refuses a file over 8 MB before it is sent), `DeleteDocument`,
  `ReadDocumentAgain` and `ReadLibraryAgain`, which emit `DataScope.Knowledge` through `LibraryWrites`.

Spec: `docs/feature-specs/wellbeing.md`.
