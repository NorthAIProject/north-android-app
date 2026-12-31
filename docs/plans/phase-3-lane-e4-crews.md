# Phase 3, Lane E4: Crews and the challenge board

> Fourth of five pull requests of Lane E, on branch `feat/crews`. iOS files: `CrewsScreen.swift`, `CrewsService.swift`,
> `MoreScreen.swift` (how links open a crew); the rest of `docs/feature-specs/crews.md` is E5. Module: `:feature:crews`
> (empty until now). E3 (contacts, phone number, Facebook) stays open.

**Goal:** see your crews, start one, join one from its link, and in it see everybody's day, streak and week, set the
weekly challenge, invite, remove or block somebody, and leave.

**Not here (E5):** the chat, the Chat / Challenge switch, the live stream, and the unread badges. A badge that nothing in
the app can clear would be worse than none, so the badges come with the chat that clears them. Until then a crew opens
on its board.

## What the server does (read at the pinned SHA; `internal/crews` has not changed since)

- `POST /crews` trims the name; empty or over 40 characters is a 422 on `name`. It is not safe to repeat: two calls make
  two crews.
- `GET /crews/join/{code}` is public: the crew's id, name and size. An unknown code is a 404.
- `POST /crews/join/{code}` is safe to repeat. Full, and blocked by or blocking the owner, are a 422 on `crew`, worded
  the same whichever way the block points.
- `GET /crews/{id}` and everything under it answer 404 to somebody who is not in the crew.
- `DELETE /crews/{id}/members/{me}` leaves. An owner who leaves hands the crew to the longest-standing member, and the
  last one out deletes it.
- An admin may remove plain members and set the challenge. iOS shows both to the owner only (`isOwner`), and so does this.
- `weekProgress` is 0 without a challenge. The challenge's `kind` is closed in the contract.
- Blocking (`POST /blocks/{id}`) is the friends slice's. The person stays on the board.

## Decisions

- **A link always asks first** (Phase 1 review: any web page can fire a `khepri://` link). iOS joins at once. The link
  opens `Sheet.JoinCrew(code)` over More's Crews: the crew's name and size, what its members will see of you, Join and
  Cancel. The route carries the code, so it comes back after process death, and a link tapped over an open crew leaves
  that crew where it was. A crew you are already in opens without a question.
- **The code on disk is only for before the session.** The sheet takes it out of `PendingLinks` as it opens. A code still
  there at sign-in, in a process that never saw the link, opens the sheet then (`WaitingCrewLink`, started when the app
  is first in front). `ScreenAsk.JoinCrew` goes: nothing would consume it.
- **A crew opens through `AppDestination.CrewChannel`,** from the list too, so a double tap opens one space. The route
  gains the name, which heads the page before anything loads, as on iOS.
- **Not in the crew (any more)** says so once and closes the page, as the iOS space does; the board's own 404 on iOS is a
  bare error.
- **A name being typed** stays in its dialog when the server refuses it, with the reason. iOS closes the alert and loses
  it.
- **Remove is the swipe and a menu row** and does not ask, as on iOS. **Block is a menu row** and asks, with the iOS
  words. **Leave** asks.
- **Nothing is stored on disk:** it is what other people did today. Offline messages come with E5.
- **`DataScope.Crews`** is what these writes emit; blocking emits `Social`, which the board hears too. Today shows
  nothing of a crew and ignores it.
- `BlocksApi` moves to `SharedApiModule`, and `ProgressLine` to `:core:ui`: Friends and Crews both use them.

## Tasks

- [ ] **1. Navigation:** the name on `CrewSpace` and `CrewChannel`; `CrewJoin` opens `Sheet.JoinCrew`.
- [ ] **2. Shared pieces moved:** `BlocksApi`, `ProgressLine`; `DataScope.Crews`.
- [ ] **3. Domain and data:** crews, preview, join, create, board, remove and leave, challenge, block. Request tests pin
  every path and body; the contract's goldens are the fixtures.
- [ ] **4. Crews list,** with New Crew.
- [ ] **5. Join sheet** and `WaitingCrewLink`.
- [ ] **6. The board:** members, challenge, its editor, invite, remove, block, leave, not in the crew.
- [ ] **7. Flow `crews`:** a link tapped before signing in, the question, the board, a challenge set by its owner, a crew
  started, a crew left; seeds, `debug` and `minified`, Android 17 and 9.
- [ ] **8. Docs, parity rows, `check`, review.**
