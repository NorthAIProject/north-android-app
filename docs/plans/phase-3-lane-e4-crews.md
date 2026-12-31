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
  Cancel. A link tapped over an open crew leaves that crew where it was. A crew you are already in opens without a
  question. `ScreenAsk.JoinCrew` goes: nothing would consume it.
- **The code stays on disk until the question is answered:** joined, already in, refused for good, or Cancel (Back says
  the same; a swipe does not close the sheet, so nothing closes it unanswered but the app). `WaitingCrewLink` opens the
  sheet for a code still waiting at sign-in, launch included, so a killed app does not lose it. Not each time the app
  comes forward: it would take the place of a sheet being filled in. At launch it does not
  cover a form More came back with. A question pushed aside by a link to another tab waits for the next launch; a second
  crew's link takes the first one's place for good, as one code of each kind is kept.
- **A crew opens through `AppDestination.CrewChannel`,** from the list too, so a double tap opens one space. The route
  gains the name, when it is known, which heads the page before anything loads, as on iOS. A link for the crew already
  open reads its board again; in E5 it will also change the channel.
- **Not in the crew (any more)** says so once and closes the page, as the iOS space does; the board's own 404 on iOS is a
  bare error.
- **A name being typed** stays in its dialog when the server refuses it, with the reason. iOS closes the alert and loses
  it. When the answer is lost instead, sending again could make a second crew: the list is read first, and a crew of that
  name that was not there before is the one it made. The field takes 40 characters at most, since the server's reason is in English only.
- **Leaving does not trip the page's own "no longer in this crew":** the page closes before it hears its own write.
  `Navigator.close` takes a crew's space away wherever it sits, so leaving also works from another tab, and under a
  link's question.
- **A crew of one reads "1 person".** iOS says "1 people".
- **Remove is the swipe and a menu row** and does not ask, as on iOS. **Block is a menu row**, and the swipe on the rows of a
  crew you do not own, and asks, with the iOS words. **Leave** asks.
- **Nothing is stored on disk:** it is what other people did today. Offline messages come with E5.
- **`DataScope.Crews`** is what these writes emit; blocking emits `Social`, which the board hears too. Today shows
  nothing of a crew and ignores it.
- `BlocksApi` moves to `SharedApiModule`, and `ProgressLine` to `:core:ui`: Friends and Crews both use them.

## Tasks

- [x] **1. Navigation:** the name on `CrewSpace` and `CrewChannel`; `CrewJoin` opens `Sheet.JoinCrew`.
- [x] **2. Shared pieces moved:** `BlocksApi`, `ProgressLine`; `DataScope.Crews`.
- [x] **3. Domain and data:** crews, preview, join, create, board, remove and leave, challenge, block. Request tests pin
  every path and body; the contract's goldens are the fixtures.
- [x] **4. Crews list,** with New Crew.
- [x] **5. Join sheet** and `WaitingCrewLink`.
- [x] **6. The board:** members, challenge, its editor, invite, remove, block, leave, not in the crew.
- [ ] **7. Flow `crews`:** a link tapped before signing in, the question, the board, a challenge set by its owner, a
  member blocked and removed, a crew started, a crew left, the same link twice; and a link tapped by somebody who then
  goes through onboarding. Seeds, `debug` and `minified`, Android 17 and 9.
- [ ] **8. Docs, parity rows, `check`, review.**
