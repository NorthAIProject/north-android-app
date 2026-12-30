# :core:health

Reads Health Connect and sends it to the server, and saves finished workouts there. Features see only `HealthConnection`
and `HealthWorkouts` (`:core:common`) and open the system's screens with `rememberHealthAsk` (`:core:ui`).

- `read/`: `HealthRecords` is Health Connect in plain types, and `HealthConnectRecords` the only class that names one of
  its records. `HealthReader` turns days into a `HealthSnapshot`, which lives in memory only.
- `send/`: a snapshot as requests. Each one names `health_connect`; without a source the server takes it for Apple Health.
- `sync/`: `HealthTransfer` is one sync, `SyncRuns` sees that there is one at a time, `HealthSync` is what the screens
  see, `HealthSyncStore` the account's switch, permission names and counts. No health value is ever stored on the phone.
- `background/`: the hourly worker, its schedule, and the question whether anything changed since the last sync. Only
  the worker begins a read without the app in front.
- `write/`: a finished workout, saved for the phone's other apps. The sync leaves out what this app wrote.

When Health Connect fails, the person sees "did not answer" and nothing is logged. The cause is in the
`HealthReadException` that `HealthConnectRecords.reading` throws.

`maestro/flows/health-connect.yaml` runs all of it on a device, on data written by `spikes/health-seeder`. A kind added
here goes into that seeder and the flow's fixture too: the library can name a total that Android does not know.

A kind of data is one line in `HealthKind` and one permission in the manifest; a test holds the two together, and Google's
health declaration for the app has to name it too. Why it reads the way it does: `docs/spikes/S4-health-connect.md` and
`docs/plans/phase-4-track-h1-health-connect-sync.md`; saving and the background: `docs/plans/phase-4-track-h3-health-connect-write-and-background.md`.
