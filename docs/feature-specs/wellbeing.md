# Feature spec: wellbeing

> Modules `:feature:wellbeing:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Care:** water presets with undo, last night's sleep sheet, habits and reminders (add sheets with weekday picker), This Week chart.
- **Mind:** journal with mood trend and a Write sheet.
- **Knowledge:** searchable library, Write a Note, Add a File, Re-read Everything, document text view with heading jumps.
- **API:** care (10), journal get/write, knowledge (8, one multipart).


## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Care/CareScreen.swift` | 378 |
| `K/khepri/Features/Knowledge/KnowledgeDocumentView.swift` | 184 |
| `K/khepri/Features/Knowledge/KnowledgeScreen.swift` | 274 |
| `K/khepri/Features/Knowledge/KnowledgeService.swift` | 67 |
| `K/khepri/Features/Mind/JournalScreen.swift` | 138 |

## Where Android differs

- **Row actions** are a visible menu as well as a swipe, for drinks, habits, reminders and documents.
- **Changes to Care go one after another**, since each answers with the whole page: on iOS two quick taps can show the older answer last. A refusal is shown beside what was asked, not at the top.
- **Changing a night sends back its bedtime, wake time and notes**, which the form does not show. iOS sends the form alone, and the server drops the rest.
- **Something removed elsewhere** leaves the page instead of failing at every tap.
- **The days of the week chart are named in the reader's language.** iOS shows the server's English names.
- **What is typed in a sheet, and a search, survive process death.**
- **The library and an open document follow the server while it reads**: every 5 s, only in front, for two minutes at most. On iOS they are pulled to refresh. The server does not call a document pending while it waits to be read again, so that wait starts at the tap.
- **Read Again can be tapped again** once two minutes have passed without an answer. On iOS it stays queued until the page is closed.
- **A CSV keeps its rows.** iOS joins them into one paragraph.
- **A long block is laid out in pieces**, so a file of 8 MB without a blank line still opens. The pieces look like one block.
- **A file picked under a name without an ending** is sent with the one its type calls for, since the server goes by the ending. iOS file names always have one.
- **A sleep sheet brought back the next day** starts on a new night, and sends nothing of the old one.
- **There is no search field over an empty library.**

## Known limits

- The server says why a document could not be read in English only. iOS has the same.
- A note longer than 100,000 characters is not kept if the system ends the app before it is saved: Android cannot store more.
- Leaving Knowledge while a file is being sent does not stop it, but coming back does not show it. iOS has the same.
- "Due today" under a habit reads as "ends today" in Portuguese and Spanish: the words come from the iOS catalogue.

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
