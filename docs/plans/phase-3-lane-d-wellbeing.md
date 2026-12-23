# Phase 3, Lane D: Care, Mind and Knowledge Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The three sections of More that are still placeholders: Care, Mind (the journal) and Knowledge, at iOS parity.

**Architecture:** A new `:feature:wellbeing` (domain, data, ui) with one repository per section. Care answers every write with the whole page, so its ViewModel shows what the server sent and never adds up by itself. The document reader needs Markdown blocks, which reports and the weekly review will use too, so the parser and its view go to `:core:ui`.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `CareApi`, `MindApi` and `KnowledgeApi`, one hand-written multipart upload), Maestro. No new dependency.

**Spec:** `docs/feature-specs/wellbeing.md` and the Swift files it lists, with `Core/UI/MarkdownBlocks.swift` and `Features/Day/AmountField.swift`, read at iOS `f6d0a21`. Server rules read at the contract's pin. Also `docs/plans/phase-3-feature-lanes.md` Lane D item 4.

Branch `feat/phase-3-lane-d-wellbeing`, from `main`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- Nothing here is written to disk (`docs/design.md` 6.5), except text being typed, in `SavedStateHandle`.
- Bounds, from iOS and the server: water 1 to 5000 ml; sleep 0 to 16 h in steps of 5 minutes, more than zero; quality and mood 1 to 5; a file up to 8 MB, PDF, Markdown, CSV or text.
- The server counts its text limits in bytes (a habit's name 120, a journal entry 4000, a note's title 200), so the forms set none of their own: a refusal is shown and the text stays.
- A time the server sends that does not parse is shown as it came; it never fails the page.
- Weekdays go to the server as 0 (Sunday) to 6. The order they are drawn in follows the language's first day of the week.
- A habit's area goes by key (`fitness`, `health`, `work`, `learning`, `personal`, `other`), never by its translated name.
- Care writes run through `AccountWrites` and emit `DataScope.Day`, which Today and My Day read. The journal and Knowledge are shown nowhere else: they emit nothing, and the screen reloads itself.

## Decisions

1. **A sheet closes only once the server has taken it.** On iOS the sleep, habit and reminder sheets close whatever the answer, and a refusal loses what was typed. Here they stay open and say why, as the journal and note sheets do on both.
2. **Changing last night keeps what it does not show.** The server replaces the whole night, and iOS sends only the hours and the quality, so bed time, wake time and notes are wiped, and the form starts at 7 h 30 whatever was logged. Android starts from the logged night and sends the rest back as it came. A night that was logged without a quality stays without one until it is picked, and one whose length is off the steppers' grid (7 h 32, 18 h) keeps its minutes until a stepper is touched.
3. **Care's writes go one after another.** Each answer is the whole page, so two at once could leave the older one on screen. A habit or reminder being changed is switched off until its answer. A read that began before a write never lands over that write's answer: the sheets write from their own ViewModels, and reach the page only through the reload they announce.
4. **A reminder needs a day.** iOS lets it be saved with none, and the server then takes that as every day.
5. **Rows have a visible menu as well as a swipe**, as everywhere on Android: Undo on a drink, Delete on a habit, a reminder and a document.
6. **A document being read is read again by itself**, every 5 seconds while one is pending and the screen is in front, so "Being read…" ends without a pull. iOS waits for the pull. It stops after two minutes: a document can be stuck, and a pull starts it again.
7. **Searching** waits 300 ms, as iOS. An answer to an older question is dropped, and a failed search says so instead of "Nothing matches yet."
8. **A document is a pushed page**, `Route.KnowledgeDocument(id, title)`; the four forms are sheets that survive process death.

## Review Focus

- A double tap on "+250 ml" on a slow connection: one drink (Task 2, `a double tap logs one drink`).
- Last night came from a watch or the web with bed times, and only the quality is changed: the times are still there (Task 3, `changing a night sends back what the form does not show`).
- Last night is 7 h 32 or 18 h, off the steppers' grid: opening and saving the form does not change it (Task 3, `a night off the grid keeps its length`).
- An amount or a habit's name typed, and the save refused: it is still there, with the reason (Task 3, `a refused habit stays typed`).
- A search answered out of order: the last question wins (Task 6, `an answer to an older search is dropped`).
- A document deleted elsewhere is opened or deleted: the page says so, and the list drops it (Task 6, `a document that is gone leaves the list`).

---

### Task 1: The module and its data

**Files:** `settings.gradle.kts`, `app/build.gradle.kts`, `feature/wellbeing/{domain,data,ui}/build.gradle.kts`; domain `model/{Care,Journal,Knowledge}.kt`, `repository/{CareRepository,JournalRepository,KnowledgeRepository}.kt`, `usecase/{CareUseCases,JournalUseCases,KnowledgeUseCases}.kt`; data `repository/*Impl.kt`, `remote/{CareMappers,JournalMappers,KnowledgeMappers,KnowledgeUploadApi}.kt`, `di/WellbeingDataModule.kt`.

**Interfaces produced:**
- `Care(water: Water, lastNight: Night?, habits: List<Habit>, reminders: List<Reminder>, waterWeek: List<DayAmount>, sleepWeek: List<DayAmount>)`
- `Night(minutes, quality: Int?, bedtime: String?, wakeTime: String?, notes: String?)`
- `sealed interface CareChange { Drink(ml); UndoDrink(id); Sleep(night); NewHabit(name, area, days); HabitDone(id, done); DropHabit(id); NewReminder(label, time: LocalTime, days); ReminderOn(id, on); DropReminder(id) }`
- `interface CareRepository { suspend fun care(): Outcome<Care>; suspend fun change(change: CareChange): Outcome<Care> }`
- `interface JournalRepository { suspend fun journal(): Outcome<Journal>; suspend fun write(content: String, mood: Int?): Outcome<Unit> }`
- `interface KnowledgeRepository { library(); search(query); document(id); addNote(title, body); upload(file: PickedFile); delete(id); readAgain(id); readAllAgain() }`, each an `Outcome`

- [ ] Failing tests: `each change sends what the contract asks` (one request per `CareChange`, times as `HH:mm`); `a night without a quality or times sends none`; `a status this build does not know reads as ready`; `a file goes up under its own name` (all against the contract's goldens and a stub server).
- [ ] Repositories, mappers and use cases; the write use cases through `AccountWrites`, Care's emitting `DataScope.Day`.

### Task 2: Care's page

**Files:** ui `care/{CareUiState,CareEvent,CareViewModel,CareScreen,WaterSection,HabitRows,ReminderRows,WeekSection}.kt`, `navigation/WellbeingEntries.kt`; `core/charts/.../DayBars.kt`. `AmountField`, `AddButton` and `FieldAndButton` move from Quick Add to `:core:ui` in a commit of their own.

**Interfaces consumed:** `ObserveCare`-style reads through `LoadedPage` and `ChangeCare`. **Produced:** section `care`.

- [ ] Failing tests: `a double tap logs one drink`; `changes go one after another, and the last answer is what shows`; `a read that began before a write does not replace its answer`; `a refused change keeps the page and says why`; `a drink undone elsewhere has the page read again`; `a write elsewhere to the day reloads Care`.
- [ ] Water: the total of the target, the bar (full at the target, never past it), +250 and +500, another amount, the day's drinks. Last night: slept, quality, in bed, Log Last Night or Change. Habits with their streak, Due today or Not today. Reminders with their time, "due now" in ember, and a switch. This Week only when either week has something.
- [ ] Screenshots: a full day, an empty one, failed, one refused; dark, font scale 2.0, pt-PT.

### Task 3: Care's sheets

**Files:** ui `care/sheets/{SleepSheet,HabitSheet,ReminderSheet}.kt` with a ViewModel each; `core/navigation` `Sheet.LogSleep`, `Sheet.NewHabit`, `Sheet.NewReminder`. `WeekdayChips` moves from `:feature:training:ui` to `:core:ui` in a commit of its own. Training's test tags and goldens stay the same: its Roborazzi check runs right after the move, and its device flow with Task 7.

- [ ] Failing tests: `changing a night sends back what the form does not show`; `a night off the grid keeps its length`; `a new night starts at 7 h 30 and quality 3`; `a refused habit stays typed`; `a habit needs a name and a day`; `a reminder needs a name and a day, and starts at 19:00`; `what was typed comes back after process death`.
- [ ] The three forms, their save off until they can be saved, the time picker following the device's 24 h setting.
- [ ] Screenshots: each form; font scale 2.0, pt-PT.

### Task 4: The journal

**Files:** ui `journal/{JournalUiState,JournalViewModel,JournalScreen,WriteEntryViewModel,WriteEntryScreen}.kt`; `core/navigation` `Sheet.WriteJournal`.

- [ ] Failing tests: `the averages show only with check-ins behind them`; `an entry goes without a mood unless one is added`; `a refused entry stays typed`; `a saved entry is on the page behind the sheet`.
- [ ] Mood and energy to one decimal, "Average of your last 5 check-ins, out of 5."; the entries with date, time and mood; Write in the top bar.
- [ ] Screenshots: entries, empty, failed, the form; dark, font scale 2.0, pt-PT.

### Task 5: Markdown blocks

**Files:** `core/ui/.../markdown/{MarkdownBlock,MarkdownDocument,MarkdownBlocks}.kt`.

**Interfaces produced:** `sealed interface MarkdownBlock`; `fun parseMarkdown(text: String): List<MarkdownBlock>`; `fun List<MarkdownBlock>.outline(): List<MarkdownHeading>`; `@Composable fun MarkdownBlockText(block, modifier)`.

- [ ] Port `MarkdownBlockTests` (seven tests) first, then the parser. `MarkdownDocument` and its four tests wait for Reports, which is the first to need them.
- [ ] Draw each block as iOS: a heading read as one, a bullet, a number in its capsule, code scrolling sideways, a quote with its bar, a rule.
- [ ] Screenshots: every block; dark, font scale 2.0.

### Task 6: Knowledge

**Files:** ui `knowledge/{KnowledgeUiState,KnowledgeViewModel,KnowledgeScreen,DocumentRow,SearchResults}.kt`, `knowledge/note/{NoteViewModel,NoteScreen}.kt`, `knowledge/document/{DocumentViewModel,DocumentScreen}.kt`; `core/navigation` `Sheet.WriteNote`, `Route.KnowledgeDocument`.

- [ ] Failing tests: `an answer to an older search is dropped`; `a document that is gone leaves the list`; `the library is read again while a document is being read, only in front, and not for ever`; `a file over 8 MB is refused before it is sent`; `an upload is sent once`; `a failed document offers Read Again, once`; `the counts leave out the zeros after the first`.
- [ ] The library with its counts, the menu (Write a Note, Add a File, Re-read Everything), the empty state with both ways to start, search with the matched words marked, the upload in progress.
- [ ] The file picker offers what a `.md` file is reported as on Android (often `application/octet-stream`); a file the server cannot read is refused by the server, with its reason.
- [ ] The document: kind, size, when it was read; its contents when it has more than one heading, each jumping to its place; the text, selectable, in a lazy list, since a document can be long.
- [ ] Screenshots: a library, empty, searching, no matches, a document, one failed, one still being read; dark, font scale 2.0, pt-PT.

### Task 7: Close the lane

- [ ] The local backend runs the server's worker (`cmd/worker`), which reads documents: without it a note is "being read" for ever. `maestro/README.md` says so.
- [ ] By hand on the emulator: a `.md` file and a PDF picked, uploaded and read.
- [ ] `maestro/flows/care.yaml` (water by button and by amount, undo, a night, a habit added and done, a reminder), `journal.yaml`, `knowledge.yaml` (a note written, found, opened, a heading jumped to). Both builds, API 37 and 28; then the whole flow suite.
- [ ] Parity rows, `docs/feature-specs/wellbeing.md` (what differs), `docs/feature-specs/today.md` (Quick Add's Sleep link now opens Care), Fable's review and its fixes, PR.
