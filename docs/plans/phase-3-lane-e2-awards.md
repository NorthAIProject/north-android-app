# Phase 3, Lane E2: Awards

> Second of five pull requests of Lane E, on branch `feat/phase-3-lane-e2-awards`, stacked on E1. iOS files:
> `docs/feature-specs/friends.md` (Awards), and `NorthKit/Awards` for the coins. Module: `:feature:friends`.

**Goal:** see the badges you have and how far along the rest are, this month's challenge, a friend's awards, and a moment
of celebration when one is earned.

## What the server does (read at the pinned SHA)

- `GET /awards`: `earned` (badges and monthly medals together, oldest first) and `locked` (badges only, each with
  `progress`). "N of M" counts badges only. `monthlyChallenge` may be missing. Names arrive in the request's language.
- `GET /awards/unseen`: earned and not celebrated on any device, medals after the badges.
- `POST /awards/{id}/seen` answers 204 again for one already seen, so it may be sent again. 404 for one not earned.
- A profile carries `awards` and `monthlyChallenge` when they are shared (`shares.awards`); private areas never leave
  their owner. A badge moment of the feed carries `badges`, a monthly one `monthly`.
- `rarity` is text ("12%", "<1%") or missing.
- A badge is granted inside the write that earns it, so one read of the unseen after a write is enough. A daily sweep
  grants what was missed. The catalogue has 31; the ones a flow can reach by itself are the first workout, the first
  record, the first journal entry, the first milestone, a goal on time and the first follower.
- `GET /awards` also gives your own `handle`, and `GET /profiles/{handle}/awards` gives somebody's whole list, `shared:
  false` with none when they keep it private.

## Decisions

- **Everything but the coins is in `:feature:friends`.** Progress shows the awards card through a new
  `EntryInstaller.headers: Map<AppTab, @Composable () -> Unit>`, which the tab's root places above its first row, as
  `floats` is for the orb. Progress knows nothing of awards, and its goldens do not change.
- **The coins are in `:core:ui`** (iOS: `NorthKit`) and take plain values: badge, area, month, target. They are drawn from
  `MedalCatalog.kt`, which `tools/medals_to_kotlin.py` generates from `core/api/contract/medals.json`, the file the web
  draws from: nothing is read or parsed while a screen draws. A test of the tools fails when the two differ, when a colour
  cannot be read and when a badge has no glyph. Unknown area: slate. Unknown badge: no glyph. Text on a coin is sized from
  the coin, never from the font scale. A locked coin is greyed by its own colours: no colour filter on Android 9.
- **Acknowledgements gains the Lucide notice** (ISC, with Feather's MIT portions). iOS ships the glyphs without it.
- **More's `awards` section** and `khepri://awards` open the awards screen. **The Progress card** and **View on Profile**
  open your own profile over Progress, or the awards screen without a handle, as iOS.
- **Somebody's "See All" reads their list again by handle.** iOS hands over the list it holds; a route carries only ids,
  and this one survives process death and asks what is shared now.
- **An award's sheet is part of the screen it was tapped on**, held in its ViewModel: a feed coin cannot be read again by
  id, and iOS restores no sheet either. After process death the screen comes back without it.
- **`AwardsCenter` is a singleton**, a port of iOS's: what is pending, what was shown, what was celebrated in this
  session, and what is still owed to the server. Its calls run on `@AccountScope`; a `SignOutCleaner` clears it, and an
  answer for an earlier account is dropped. Marking seen emits nothing: no other screen shows it, and the centre listens
  to the bus itself.
- **It asks for unseen badges** when the app opens signed in, each time it comes forward, and after any announced write.
  One read runs at a time, with one more after it when something changed meanwhile.
- **The celebration is a full-screen dialog over everything**, from a new `EntryInstaller.cover`, drawn by `MainTabs`. It
  opens only in the signed-in phase and when nothing else holds the person: no sheet, no full-screen route (a workout
  under way), no guided tour, no consent question. Once up it stays up. Closing it, by Done, View on Profile or Back,
  marks what was shown. One that joined and was never on screen waits for the next time.
- **The coin turns in once** with a spring; with Reduce Motion it fades. One success haptic per page.
- **Nothing is cached on disk**, as iOS.
- `CLAUDE.md` names what `EntryInstaller` offers; the sentence on `headers` and `cover` is the owner's to add.
  `docs/feature-template.md` is updated here.

## Tasks

- [x] **1. Coins:** `CoinMedal`, `MonthlyCoin`; `MedalsTests` ported (month labels on Android 9 too, from the flow);
  goldens of every glyph, locked, monthly, at font scale 2.0. The Lucide notice.
- [x] **2. Domain and data:** awards, somebody's awards, unseen, seen; `AwardsModel` and `AwardsCenter` with their iOS
  tests; profile and feed mappers. `AwardsCenter` stops telling the server of an award it answers 404 for, where iOS
  tries for ever. Nothing runs it yet: task 6 calls its `watch()` from `SessionLifecycle`, and `refresh()` each time the
  app comes forward.
- [x] **3. Awards screen**, award sheet, challenge row, somebody's awards. The list is read again after any write, since
  any can earn a badge; iOS waits for a pull.
- [x] **4. Coins in the feed and on a profile.** In the feed they are under the moment, side by side, where iOS overlaps
  them beside its title: each keeps a 48 dp target.
- [x] **5. Progress card** through `headers`. The root places them with `TabHeader(tab)`. A tap before the awards are read
  opens the awards screen; a failed reload keeps the card, where iOS empties it.
- [x] **6. Celebration** through `cover`. `MainTabs` tells it whether the person is free; it waits for the guided tour from
  before the tour starts. View on Profile waits two seconds at most for the handle, then opens the awards screen.
- [ ] **7. Flows:** `awards` (a badge waiting at sign-in, there again after a kill, gone after Done; a first workout
  celebrated). `maestro/common/close-award.yaml` closes a celebration if one is up, used by the flows that can earn a
  badge; seeds mark what they earn as seen, except this one. The whole device suite on both builds, docs, gate, review.
