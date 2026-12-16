# :feature:checkins:data

DTO mappers, repository implementation, Hilt module. Nothing is cached.

`CheckInRepositoryImpl`: today's check-in (`today`, or none) and the streak from `GET /check-ins` (`TodayCheckIns`), `PUT /check-ins/today` (a full
overwrite: wins, challenges, notes, tags and `source = "android"` are always sent, unset stress and sleep quality are
left out), the coach's note from `POST /check-ins/today/reply` (a consent refusal or blank text is no note), and the
active goals from `GET /goals`. The deployed server stores `android` as `ios` until backend B4 ships. Spec:
`docs/feature-specs/checkins.md`.
