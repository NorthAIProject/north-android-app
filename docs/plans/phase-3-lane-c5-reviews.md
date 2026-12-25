# Phase 3, Lane C5: Weekly review, Recap, Reports

> Fifth and last pull request of Lane C, on branch `feat/phase-3-lane-c5-reviews`, stacked on C4. iOS files:
> `docs/feature-specs/reviews.md`. Module: `:feature:reviews` (empty until now). The Horizon share card comes here too.

**Goal:** close the week (what happened, priorities, goals in order, how hard to train), read the coach's reports, and see
and share the last 7 or 30 days.

## What the server does (read at the pinned SHA)

- `GET /weekly/review` plans next week from Friday on, this week before that. It asks for the week's report when there is
  none, so `report.ready` is false for a minute. `suggestedVolume` is an open string; only `deload` with a reason is shown,
  and never chosen for the person.
- `PUT /weekly/focus` ranks the goals first and saves the focus after, trims priorities, drops blank ones, refuses one over
  120 characters or more than three (422). Goals left out of `goalOrder` become unranked: send them all. An id that is no
  active goal refuses the whole save, and a save that failed may still have ranked the goals.
- `GET /recap?range=` holds every day of the window, empty ones too, and is computed each time. `range` answers as an open
  string.
- `POST /recap/share` posts at once, also when training is not shared; `trainingShared: false` then means only the person
  sees it. Asking again with `shareTraining: true` updates that same post and turns sharing on.
- `PUT /reports/{id}/helpful` takes `null` to clear, so the key must be sent. `kind` and `status` are closed enums.
- Reports and the recap's highlights are written in the person's language by the server.

## Decisions

- **Nothing here is cached on disk.** iOS keeps nothing either; a report is private text about a person's health.
- **The weekly review is a form:** `Sheet.WeeklyReview` survives process death with its step, priorities, order and volume.
  An order brought back is merged with the goals just read: gone ones dropped, new ones last. A swipe does not close it
  once something was changed. Back goes to the step before, and leaves from the first.
- **Goals are put in order by dragging a handle**, as on iOS, with Move Up and Move Down as TalkBack actions, the words
  Training's exercise menu uses. The list is a plain column: a person has few active goals.
- **A saved week emits** `DataScope.Goals` and `DataScope.Training` (the plan's sets follow the volume).
- **`Sheet.Recap`** opens from Today's "Your week" card only, as on iOS; no link leads to it. Today reads the week's recap
  itself (`RecapApi` becomes shared) and shows the card once it has it, a week of zeros too. That moves every golden and
  device flow of Today. Both draw `:core:charts` `AreaBars`.
- **Posting with training shared** emits `DataScope.Social`.
- **The share image** is a composable drawn off screen at a fixed density and font scale into a `GraphicsLayer`, written as
  PNG to `cacheDir/shares`, and handed out by a provider of the app's own (`SharedImageProvider`, not exported, one read
  grant per share, names it made only). `PhotoLeftovers` clears it after a day and sign-out empties it. `ACTION_SEND` with
  the image and the line of text. Without an image the text goes alone.
- The Horizon card shows at most three lifts, ranges only, with the disclaimer, and is offered only for the plain forecast.
- **A link to one report** (`/app/reports/<id>`, what the server's notification carries) opens that report over the list;
  iOS stops at the list.
- **Reports:** archive asks nothing on iOS and has no undo there; the same here. A rating is shown at once and put back
  when it is refused.

## Tasks

- [x] **1. The share capture, proved first** on Android 9 and 17: a composable never shown on screen becomes a 1080 x 1350 PNG
  from a software bitmap, and the chooser previews it. If it cannot be done well, the cards are drawn on a `Canvas`.
- [x] **2. Domain and data** of the three, with `PeriodRecapTests` and `WeeklyTests` ported. `{"helpful":null}` is sent as
  written, pinned by a request test.
- [x] **3. Reports:** the section with the archived toggle, a report's page (lead, sections, rating, archive), its link.
- [x] **4. The weekly review.**
- [x] **5. `AreaBars`, the recap sheet, posting to friends, Today's card.**
- [x] **6. The recap's share card and Horizon's.**
- [x] **7. Flows** `weekly-review`, `recap`, `reports`, their seeds, Today's flows again, docs, gate, review.

Task 1 and 2 to 4 do not touch each other: if the cards take long, they become a pull request of their own.
