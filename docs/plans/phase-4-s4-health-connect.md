# S4: Health Connect trial

> Branch `spike/health-connect`. Step 2 of "Next steps" in `docs/HANDOFF.md`. Throwaway code in `spikes/` only: nothing
> in `core/`, `feature/` or `app/`, no backend change and no upload. The result goes in `docs/spikes/S4-health-connect.md`.

**Passes when:** there is a table of iOS metric → Health Connect record → decision, and a background read has worked.
**If it fails:** the app syncs in the foreground only, with a shorter backfill.

## Two apps

An app may read its own data however old it is, and one that is in front needs no background permission. One app that
writes and reads would pass without proving anything. So:

- `health-seeder` writes made-up records: 5, 45 and 80 days old, on the day the clocks changed, and in another time zone.
- `health-reader` holds what the product would hold, and logs what it can see under the tag `S4`.

## Checks

Every claim about a permission runs twice, without it and with it. When both runs give the same result, the check proves
nothing, and the result says so.

| # | Question | Evidence |
|---|---|---|
| 1 | Is Health Connect there, and which features? | `getSdkStatus` and the feature flags, Android 17, 14 and 9 |
| 2 | Does 90 days need the history permission? | Days seen by the reader, without and with it |
| 3 | Does a read in the background work? | A periodic worker, run by the system after Home and `am kill`, logs its process state beside what it read; without and with the permission |
| 4 | What is a changes token good for? | One token per type: a new record, nothing new, a bad token, a permission taken away |
| 5 | Can a day be keyed by its start? | `aggregateGroupByPeriod` on the day the clocks changed, and for a record from another zone |
| 6 | Can a finished workout be written, and our own be left out? | One session written by the reader, read back, and told apart from the seeder's by its origin |
| 7 | What does a workout carry? | Heart rate, distance, climb and energy added up over the session's own time and origin |
| 8 | What does the permission screen look like? | One screenshot, with background and history asked for too |

## Not covered

- Android 13 and below use an app from the Play Store. It is not installed from anywhere else: that needs a phone.
- What a real watch or phone writes, and how a phone maker's battery saver treats the worker.
- Play's health declaration.

## Tasks

- [ ] The two apps, built against the stable library
- [ ] Android 17, then Android 14, then the status on Android 9
- [ ] The mapping table, from `HealthPayload.swift`
- [ ] `docs/spikes/S4-health-connect.md`; `docs/design.md` 11.3 and `docs/platform-integrations.md` where they are wrong
- [ ] The dependency check, and what it means for Track H
- [ ] `docs/HANDOFF.md`: #38 is merged, and what comes next
