# Phase 3, Lane C4: Progress check

Branch `feat/phase-3-lane-c4-progress-check`, from C3 (`feat/phase-3-lane-c3-horizon`).

**Goal:** the iOS progress check, a section of More: photos by pose, weight and measurements on a cadence the person
picks, an estimate read from the photos, and the first check compared with the latest.

**Source:** `K/khepri/Features/ProgressCheck/*.swift`, `ProgressCheckTests`, `ProgressCheckUITests`. Server:
`internal/progresschecks` at the pin. No new dependency.

## Decisions

- It lives in `feature/progress` (package `check`): a section root for `progress-check` through `EntryInstaller.sections`,
  and the form as `Sheet.NewProgressCheck`, which holds a form.
- **Photos are private.** They are never written to disk by a cache, never logged, and never put in `SavedStateHandle`
  as bytes. A saved check's photo is loaded from its signed link (two hours) into memory only; memory is cleared at
  sign-out. The link itself is never cached: a list is always read from the server, so the section is uncached.
- `RemotePhotos` (`:core:common`, implemented in `:core:network` on the default client, whose token goes only to the
  API's own origin) answers the bytes of a link; `:core:ui` decodes them at the size drawn, off the main thread. A photo
  that does not load shows an empty frame, as iOS.
- A chosen photo is a `PickedFile` from `PickedFiles`, with a new longest side of 1600 px for this use (iOS's; the
  estimate takes 3.5 MB at most). The camera writes to a `PhotoCaptures` address, discarded once read. The file is used
  by the estimate and again by the save, so it is released only when it is replaced, removed, saved, or the sheet goes.
- The launcher for the camera and photo picker moves from `feature/planimport` to `:core:ui`; plan import uses it too.
- **Create and estimate are multipart**, declared by hand in `ProgressUploadApi`. The `check` part is the generated
  `ProgressCheckInput` through `ApiJson`, so no field is added by hand. Estimate and compare are on the 300 s list.
- Saving goes through `AccountWrites` with a `BackgroundGrace` and emits `DataScope.Day` (Today's weight and body card)
  and `DataScope.Profile` (the current weight). Deleting and the cadence emit what they change; checked per screen in
  task 2.
- Fields hold text: a half-typed "82," survives, either decimal mark reads, and what is not a number is marked and holds
  the save. An estimate fills only empty fields and says how many it filled or left.
- The date is today at most, from the injected `Clock`.
- The provider is named before a photo is sent. With no provider there is no estimate and no comparison.
- A chosen photo or a typed number asks before the form is thrown away; iOS blocks the swipe and lets Cancel through.

## Tasks

- [ ] **1. Domain and data.** `ProgressCheck`, `Measure`, `Pose`, `CheckDraft` (numbers, invalid fields, `apply`),
  changes against the check before, newest photo per pose; repository, mappers, upload API. Ports every test of
  `ProgressCheckTests` and reads the server's goldens.
- [ ] **2. Shared pieces.** `RemotePhotos` with its memory cache and sign-out, the photo composable, `PickedFiles` with a
  longest side, the launchers in `:core:ui`.
- [ ] **3. The section.** Due line, New check, comparison, reminder, the checks with delete (swipe and TalkBack action)
  and its confirmation, empty, loading, failed; previews and screenshots.
- [ ] **4. The form.** Poses with Last and Now, camera, picker, remove, estimate and its note, date, numbers, save;
  previews and screenshots.
- [ ] **5. A `progress-check` flow** (numbers and a photo saved, an estimate, a cadence, a comparison, a delete; the stub
  answers for the model), docs, gate, review.
