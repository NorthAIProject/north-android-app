# :feature:coach:data

Mappers, the reply streams, the attachment upload, the repository, Hilt module.

`CoachRepositoryImpl` keeps the conversation list and the newest page of each opened thread on `AccountSnapshots`
(`CacheKeys`); a list refresh drops stored threads no longer listed. `CoachStreams` builds the reply and resume
requests by hand (the generated client cannot read event streams) and runs them on `SseClient`; `CoachEventDecoder`
reads each frame by name (`status` is `Working`) and skips names it does not know; a flow ends after `done`. `CoachUploadApi` is
the hand-written multipart upload (field `file`), typed by `uploadType` (extension first) and named by `uploadName` (an extension added when the name has none: the server takes a document by its name alone).

Spec: `docs/feature-specs/coach.md`. Ports `Features/Coach/CoachService.swift`.
