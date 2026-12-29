# Phase 3: Prove what is already built

> Branch `test/prove-built-rows`. Step 1 of "Next steps" in `docs/HANDOFF.md`. No screen changes here: code changes only
> if a test finds a fault.

**Goal:** rows of `docs/parity-checklist.md` that have code but no proof get the missing assertion, and a tick once it
has run. A row stays open when any part of it is not proven, and the checklist says which part.

## Unit rows

Read against the test bodies and the Swift code, not the test names.

| Row | Proof | Missing |
|---|---|---|
| Launching spinner, then the right phase | `RootContentTest`, `SessionManagerTest` | That the phase is `Launching` until `/me` answers |
| Failed phase shows Try Again and Sign Out | `RootContentTest`, `SessionManagerTest` | |
| Unreadable token waits and never signs out | `SessionManagerTest`, `RootContentTest` | |
| 401 signs out; workout snapshot kept | `SessionManagerTest`, `DatabaseCleanerTest`, `RoomWorkoutStoreTest`, `WorkoutReturnTest` | |
| Every row of the link table | `DeepLinkParserTest` | Seven of the section ids |
| Link while signed out is held | `NavigationStateTest` | |
| Unknown link falls back to the browser | `LinkIntentTest`, `QueuedNavigatorTest` | |
| Rate-limit (429) message | `AuthRepositoryImplTest`, `ErrorTextTest` | That the sign-in banner shows it |

"Same crew push tapped twice still lands" stays open: the routing is tested, but there is no crew space to land in yet.

## Flow rows

| Row | Flow | Change |
|---|---|---|
| Email sign-in, sign-up, forgot password | `sign-up`, new | A refused sign-in, the reset sheet, a weak password, a mismatch, then an account and the wizard |
| Five tabs, each keeps its own stack; re-select pops | `smoke-sign-in` | A section left open under More is there on return, and More again closes it |
| Single-decision link | `decisions` | The seed writes the decision's id, and the flow opens it |
| Reflection threads | `coach-chat` | One started from the header's menu |
| Monthly challenge | `awards` | Looked for on the awards screen |
| "Show Me Around" | `onboarding` | From Settings, after the tour is over |
| Import a meal plan | `meal-import`, new | A sheet from Files, reviewed and saved; the backend reads it with no model |
| Draft review and commit | `plan-import` | None, it asserts this already |

Run on `debug` and `minified` on API 37 and `minified` on API 28 before a row is ticked.

## Not here

The camera and the photo picker for a plan (the stub cannot read a photo of a plan yet), side-by-side checks with an
iPhone, and everything that needs a real device.
