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
  API's own origin) answers the bytes of a link, kept by `mediaId`: a link is signed again over time. The ViewModel loads
  and decodes them at the size drawn, off the main thread; composables only draw what state holds. A photo that does not
  load shows an empty frame, as iOS.
- A chosen photo is a `PickedFile` from `PickedFiles`, with a new longest side of 1600 px for this use (iOS's; the
  estimate takes 3.5 MB at most). The camera writes to a `PhotoCaptures` address, discarded once read. The file is used
  by the estimate and again by the save, so it is released only when it is replaced, removed, saved, or the sheet goes.
  `ContentPickedFiles` deletes files over an hour old at the next pick: a photo a form still holds must outlive that, and
  one that is gone at the save is said, not sent without. What a dead process left goes when the section opens.
- **The camera or picker often outlives the process.** `SavedStateHandle` keeps the pose asked for, the capture's address
  and each chosen photo's address (`PendingCapture` in plan import is the model), with ViewModel tests.
- The launcher for the camera and photo picker moves from `feature/planimport` to `:core:ui`; plan import uses it too.
- **Create and estimate are multipart**, declared by hand in `ProgressUploadApi`. The `check` part is the generated
  `ProgressCheckInput` through `ApiJson`, so no field is added by hand. **It goes without a filename**: with one the server
  takes it for a file and saves the check without its numbers (seen on the local backend). Estimate and compare are on
  the 300 s list already. A 503, a 429 (one quota for both) and a field's 422 show the server's sentence.
- Saving goes through `AccountWrites` with a `BackgroundGrace` and emits `DataScope.Profile`, as does deleting: Today,
  every Insights page and the stats pages reload on it. The cadence, the estimate and the comparison emit nothing: no
  other screen shows them.
- Fields hold text: a half-typed "82," survives, either decimal mark reads, and what is not a number is marked and holds
  the save. An estimate fills only empty fields and says how many it filled or left.
- The date is today at most, from the injected `Clock`. The server's today is in the profile's zone, which may be a day
  behind the phone's, and it refuses a later date: a date nobody changed is left out, which the server reads as its own
  today.
- The provider is named before a photo is sent. With no provider there is no estimate and no comparison.
- A form with a photo or a number leaves the way the goal form does.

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
- [ ] **5. A `progress-check` flow**: numbers and a photo saved together (the numbers must be there afterwards), an
  estimate, a cadence, a comparison, a delete. The backend offers estimates only with an Anthropic client, so the local one
  gets a made-up key and its base URL pointed at `stub-ai.py`; confirm the SDK reads that URL before the first request.
  Local photo links name `127.0.0.1:9100`: `adb reverse` and a cleartext entry in the two local builds. Then docs, gate,
  review.
