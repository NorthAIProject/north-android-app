# :feature:checkins:data

DTO mappers, repository implementation, Hilt module. Nothing is cached.

`CheckInRepositoryImpl`: today's check-in (or none), the days before it and the streak with its week from `GET /check-ins` (`CheckIns`), `PUT /check-ins/today` (a full
overwrite: wins, challenges, notes, tags and `source = "android"` are always sent, unset stress and sleep quality are
left out), the coach's note from `POST /check-ins/today/reply` (a consent refusal or blank text is no note), and the
active goals from `GET /goals`. An earlier day is changed with `PUT /check-ins/{id}` and dropped with `DELETE`. The deployed server stores `android` as `ios` until backend B4 ships.

`CaptureGatewayImpl` (`CaptureGateway` in `:core:common`): reads a sentence and commits the rows kept, each as the server
sent it. It runs on `AccountWrites` and announces `Day` and `Nutrition` when anything was saved.

`InboxRepositoryImpl`: `GET /inbox`, add, file and dismiss.

Spec: `docs/feature-specs/checkins.md`.
