# Phase 3, Lane C4b: body fat range, BMI and trends in Progress check

> Branch `feat/body-fat`. Module: `feature/progress`. The server and the web version are live; this is the same feature in
> Android. It builds on `phase-3-lane-c4-progress-check.md`, whose reminder, comparison and history stay.

**Goal:** a check gives a body fat range from a tape, from photos, or both, with BMI and waist to height, and shows how each
moves over time. Photos have their faces hidden on the phone before anything is sent, and the kept ones are locked.

## Rules that must hold

- The server's numbers are shown. Only the line under the form repeats the maths, and it is held to the server's own file,
  `core/api/contract/vectors/composition_vectors.json`, copied by `syncContract`.
- Always a range, never one number. A check with a tape alone has no separate tape mark.
- Only typed numbers are tape readings: `estimatedFields` is always sent, and always empty.
- A trend breaks where the method changes (tape, photos, both, or the model that read them). Relaxed and flexed are apart.
- The pose is sent only with photos. The height on file is a hint in an empty field, never its value.
- The server's bounds, in the person's unit and language.
- Under 18 or without a birth date: no body fat, no BMI band and no slider.
- Response words are open strings; one this build does not know reads as nothing or as "other".
- No promise the app cannot keep: no "encrypted", no "zero retention", no verdict on health.

## Decisions

1. **The form is still `Sheet.NewProgressCheck`, in two steps.** Numbers first, then photos. After a save it closes and the
   result opens on a page of its own, `Route.ProgressCheckResult`. Trends are `Route.ProgressTrends`.
2. **The old "Estimate from photos" is gone from the form.** It filled numbers in; the new reading never does. Checks saved
   with it still say so.
3. **One code path hides a face.** `hideFace` (domain, pure) paints flat blocks over a box. The copy that is sent is made in
   memory, and the form shows one made by the same code with the same box. 1024 px for reading, 1600 px for keeping. Nothing more goes on the disk than
   the photo chosen, in the folder that was there before.
4. **ML Kit finds the face** (`com.google.mlkit:face-detection`, the model inside the app). No face, an error or no answer in
   a few seconds all mean the same: the box starts where a head usually is, and the form says to move it. It never blocks.
5. **Reading and saving are two calls.** The reading's id is kept with what it was made from, in `SavedStateHandle`, so a save
   that fails, or a process that ends, does not pay for a second reading. Anything that would change it drops it.
6. **The lock is on unless it was switched off.** So it is on with the first photo kept, and for photos kept on the web too.
   It is checked where photos are read (`ShownPhotos`), not where they are drawn: locked, nothing is fetched. It locks
   again when the app leaves the screen. Any biometric or the phone's own lock opens it. A phone with no lock cannot lock
   photos, which the page says; one tap shows them.
7. **Recents** show nothing of the pages with photos: `setRecentsScreenshotEnabled(false)` from Android 13, `FLAG_SECURE`
   before, which also stops screenshots there.
8. **Units are the account's**, where the page was always metric.

## Not done here

Nothing was run on a device or an emulator: the camera, face detection, the biometric prompt, recents and TalkBack wait for
one. `maestro/flows/progress-check.yaml` is rewritten for the new form and has not been run.
