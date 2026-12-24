# Phase 3, Lane D: The nudges bell and the Daily Post Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The bell on Today with its list of nudges, and the Daily Post section of More, at iOS parity.

**Architecture:** Both belong to `:feature:today` (`docs/design.md` 10.3). One repository each over the generated clients, a sheet for the bell, and a More section root for the post. A nudge's link goes through `DeepLinkParser` and the navigator, as a push tap will in Phase 4.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated interfaces), Maestro. No new dependency.

**Spec:** `docs/feature-specs/today.md`; `K/khepri/Features/Nudges/NudgesBell.swift`, `K/khepri/Features/DailyPost/*.swift` and `K/khepriTests/DailyPostTests.swift`, read at iOS `f6d0a21`. Server: `internal/nudges/api.go`, `internal/dailyposts/api.go` at the contract's pin.

Branch `feat/phase-3-lane-d-nudges`, from `main`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- `kind` and `theme` are open strings: nothing switches on them.
- `today` can be absent: not written yet, or no draft passed review.
- Posts are English in every language, and an AI-written one always says so.
- Nothing here is written to disk.
- The bell sends no `from`: only a push tap does.

## Decisions

1. **The bell's count** is read when Today opens, when the app comes back to the front, when the sheet closes, as iOS, and when the server takes a change (`DataScope.Nudges`), which can be after the sheet has closed. A failed read keeps the last count.
2. **Rows have a visible menu as well as a swipe**, as everywhere on Android: Mark Read (unread ones only) and Dismiss.
3. **A nudge that is gone** (404: dismissed on the web) leaves the list. iOS shows the error and keeps the row.
4. **One change at a time on a nudge**, so a double tap opens it once.
5. **Kudos flip at once and go back if refused**, as iOS. While one is being sent, a second tap is remembered and the last wish is what the server ends with; on iOS two quick taps can land in either order. It ends there even if the screen is left.
6. **The post's day is a `LocalDate`**, so no time zone can move it.
7. **The error on the Daily Post has Try Again.** iOS has only the pull.

## Review Focus

- A nudge's link that this build cannot place: the sheet does not close onto nothing (Task 2, `a link nobody knows stays on the list`).
- Kudos tapped twice on a slow connection: the count ends where the last tap left it (Task 3, `two quick taps end on the last wish`).
- A refused kudos after a refresh brought new numbers: only this person's kudos goes back, not the whole post (Task 3, `a refused kudos keeps the newer count`).
- The toolbar with five buttons at font scale 2.0 and in pt-PT: title and buttons stay readable (Task 2, screenshots).
- Signed out while the sheet is open: no error is shown (Task 2, `signed out shows nothing`).

---

### Task 1: The data

**Files:** domain `model/{Nudge,DailyPost}.kt`, `repository/{NudgeRepository,DailyPostRepository}.kt`; data `repository/{NudgeRepositoryImpl,DailyPostRepositoryImpl}.kt`, `remote/{NudgeMappers,DailyPostMappers}.kt`, `di/TodayDataModule.kt`; their use cases.

**Interfaces produced:**
- `Nudge(id: String, title: String, body: String, href: String, unread: Boolean, at: Instant)`; `Nudges(items: List<Nudge>, unread: Int)`
- `interface NudgeRepository { suspend fun nudges(): Outcome<Nudges>; suspend fun open(id: String): Outcome<Nudge>; suspend fun read(id: String): Outcome<Unit>; suspend fun dismiss(id: String): Outcome<Unit> }`
- `DailyPost(id, date: LocalDate, title, body, aiGenerated, kudos: Int, kudoed: Boolean)` with `paragraphs: List<String>`, `coachDraft: String`, `withKudos(given: Boolean): DailyPost`; `DailyPosts(today: DailyPost?, earlier: List<DailyPost>)`
- `interface DailyPostRepository { suspend fun posts(): Outcome<DailyPosts>; suspend fun kudos(id: String, given: Boolean): Outcome<Unit> }`

- [x] Port the four iOS `DailyPostTests` first: `splits the body on blank lines` (`"One.\n\nTwo.\r\n\r\nThree."` is three), `kudos flips once and never goes negative`, `the draft names the post` (`About today's post, "Water before meals": `), `the day is the calendar day`.
- [x] Failing repository tests against `nudges`, `daily-posts` and `daily-posts-empty` goldens and a stub server: `opening from the bell sends no from`; `no post today reads as none`; `giving is a POST and taking back a DELETE`.
- [x] Implement; tests pass; commit.

### Task 2: The bell

**Files:** ui `nudges/{NudgesViewModel,NudgesScreen,NudgesBell,BellViewModel}.kt`, `components/DateToolbar.kt`, `navigation/TodayEntries.kt`; `core/navigation` `Sheet.Nudges`.

- [x] Failing tests: `the count is read again when the sheet closes, and a failed one keeps the last`; `opening goes where the server says and closes the sheet`; `a link nobody knows stays on the list`; `a double tap opens once`; `a nudge that is gone leaves the list`; `a refused change keeps the row and says why`; `signed out shows nothing`.
- [x] The bell between the day arrows and "+" (`day-nudges`), all of which stay put when the day changes: the title becomes the way back, over the date, with a dot when something is unread, read as "Notifications, 3 unread". The list: dot, title, body, how long ago in the app's language; "Nothing needs you right now."
- [x] Screenshots: list, empty, failed, loading; dark, font scale 2.0, pt-PT; the toolbar again.
- [x] Gate for the module; commit.

### Task 3: The Daily Post

**Files:** ui `dailypost/{DailyPostViewModel,DailyPostScreen,PostCard}.kt`; `EntryInstaller.sections["daily"]`; the placeholder goes.

- [x] Failing tests: `kudos flip at once and go back if refused`; `two quick taps end on the last wish`; `a refused kudos keeps the newer count`; `a failed refresh keeps the posts`; `asking the coach carries the draft`.
- [x] Today's post with its day, "AI-written", body and the two buttons; "No post yet today"; the earlier ones, with kudos only; the footer.
- [x] Screenshots: with today, without, only earlier, failed, loading; dark, font scale 2.0, pt-PT.
- [x] Gate for the module; commit.

### Task 4: Close it

- [ ] `maestro/new-account.py` seeds three nudges, today's post and yesterday's (`--nudges`, `--daily-post`); `maestro/run.sh` passes them.
- [ ] `maestro/flows/nudges.yaml` (count, one marked read, one dismissed, one opened to its screen) and `daily-post.yaml` (kudos given and taken back, a question to the coach with the draft typed in). Both builds, API 37 and 28; then the whole suite on 37.
- [ ] `docs/feature-specs/today.md` (where Android differs), the two parity rows, Fable's review and its fixes, PR.
