# :core:health

Reads Health Connect and sends it to the server. Features see only `HealthConnection` (`:core:common`) and open the
system's screens with `rememberHealthAsk` (`:core:ui`).

- `read/`: `HealthRecords` is Health Connect in plain types, and `HealthConnectRecords` the only class that names one of
  its records. `HealthReader` turns days into a `HealthSnapshot`, which lives in memory only.
- `send/`: a snapshot as requests. Each one names `health_connect`; without a source the server takes it for Apple Health.
- `sync/`: `HealthTransfer` is one sync, `HealthSync` who starts, joins and stops it, `HealthSyncStore` the account's
  switch, permission names and counts. No health value is ever stored on the phone.

When Health Connect fails, the person sees "did not answer" and nothing is logged. The cause is in the
`HealthReadException` that `HealthConnectRecords.reading` throws.

`maestro/flows/health-connect.yaml` runs all of it on a device, on data written by `spikes/health-seeder`. A kind added
here goes into that seeder and the flow's fixture too: the library can name a total that Android does not know.

A kind of data is one line in `HealthKind` and one permission in the manifest; a test holds the two together, and Google's
health declaration for the app has to name it too. Why it reads the way it does: `docs/spikes/S4-health-connect.md` and
`docs/plans/phase-4-track-h1-health-connect-sync.md`.
