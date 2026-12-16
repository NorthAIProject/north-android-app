# :core:database

Room database (Room 3), the snapshot cache, and the cache-then-refresh plumbing every cached repository is built on.

`KhepriDatabase` holds one table, `snapshots`: server responses per account and key, as JSON. `SnapshotCache` reads them (an undecodable row is deleted and read as nothing; a disk that cannot be read is nothing, read again with backoff) and writes them with `putIf`, which checks the account inside the write transaction. `AccountSnapshots` is what a repository uses: `observe(snapshot)` gives the newer of disk and memory with the last refresh failure, `refresh(snapshot, fetch, ...)` fetches on the account scope and stores only for the account that asked; a full disk is `AppError.Storage` with the answer held in memory. `DatabaseCleaner` and `AccountSnapshots` are the sign-out cleaners. See `docs/design.md` 6.5 and `docs/feature-template.md` section 4.
