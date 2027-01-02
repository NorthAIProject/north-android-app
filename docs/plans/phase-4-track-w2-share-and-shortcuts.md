# Phase 4, Track W2: the share target and the launcher shortcuts

> Branch `feat/share-shortcuts`, made from `feat/widgets` (#52), because it needs `SessionReading` and `DayAtAGlance` from
> there. Its pull request goes to `main` once #52 is merged. iOS files: `K/KhepriShare/ShareView.swift`,
> `ShareViewController.swift`, and `K/khepri/App/Intents/`.

**Goal:** share a link or a piece of text from any app to Rumosol and keep it, file it for later, or log it; press and hold the
app's icon to capture, check in, start the workout or log water.

**Two parity rows:** Share to Khepri: Knowledge, Inbox, parse and log; Launcher shortcuts.

## Global constraints

- Everything in the repo's `CLAUDE.md`. No feature depends on another: what the share window saves goes through interfaces in
  `:core:common`, answered by the features' data, as `CaptureGateway` is.
- The words of the iOS share catalog are all in `strings.xml`, in the four languages. No new library.
- No change to the contract. It has `source: share` for the inbox already.

## Decisions: sharing

1. **A window of its own,** `ShareActivity`, over the app that shares. `MainActivity` is `singleTask`, so it would take the
   person out of the app they are in. It is not kept in the recents, and Back or Cancel returns to that app.
2. **It takes `ACTION_SEND` with `text/plain`,** as iOS takes text, one link or one web page. No files, and a stream in the
   intent is never read. Nothing is saved without a tap: any app can open this window.
3. **What was shared** is read by iOS's rules: a text that is only a link is the link; the title is the subject, else the
   link's host, else "Shared note". Different on Android, where apps share "headline, then link" as one text: when the text
   holds exactly one link, that is the link and the rest stays the text.
4. **Save to Knowledge** sends the title, and a body with the link first, then the text, then "Why it matters: …". **Save to
   Inbox** sends the title, when it is more than the link, and the same body, with `source: share`. iOS cuts that at 4000
   characters without a word. Here it is sent whole, and the server's refusal is shown with everything still there.
5. **Log It Instead** is offered for a text of at most 280 characters without a link. It uses `CaptureDraft` and
   `CaptureComposer`, so what was read can be changed and single things left out, as in Quick Add. iOS offers all or nothing.
6. **Who is signed in** may not be known yet, because sharing can start the process. The window waits for `SessionReading`
   as the widgets do. Signed out or still in onboarding: "Sign in first". Unreadable: it says that Rumosol could not be
   reached, with Try Again, and never "sign in".
7. **The question about AI data sharing** covers the app, and this window is outside it. The server saves a
   note or an inbox item whatever the answer, and the coach's later suggestion for an item is skipped without a yes
   (`internal/ai/consent.go`, `internal/jobs/worker.go`). Only reading a sentence needs it at once. When the reading is refused with `ai_consent_required`, the window
   offers "Review AI Data Sharing", which opens the app on that page of Settings, as the Coach tab does: an account that said
   no is not asked again by itself. The two saves stay possible.
8. **A save goes on when the window closes:** through `AccountWrites`, and a note tells `DataChangeBus`, so an open
   Knowledge screen behind it reloads. The Inbox is read each time it opens. A save is never tried again by itself.
9. **After a save** the window says so and closes after 1.2 s, as on iOS, or later when the person's accessibility settings
   ask for more time. When part of a sentence was not logged it stays until it is closed. After a failure everything typed is still there, also after Android ended the process.

## Decisions: shortcuts

10. **Made by the app, not by a file in the manifest.** The app has another package name as `.debug` and `.minified`, and its
    own language below Android 13; a file would need the first written out and would ignore the second. They are made again
    when the language changes and at each start.
11. **Four, in this order,** because launchers show about four: Capture, Check In, Start Workout, Log Water. iOS's order, with
    its "Show Exercise" left out (decision 14).
12. **The first three open the app** with an action of their own, as no link leads to Quick Add or the check-in: Capture opens Quick Add, Check In `CheckInFlow`, Start Workout
    `NextWorkout(start = true)`. Quick Add gets an `AppDestination`. Signed out, the destination waits for the sign-in, as a
    link does.
13. **Log Water logs 250 ml at once** and says so, as iOS does without opening the app. It is never a link: links can come
    from any web page, and one must not write. It goes to an activity that other apps cannot start and that shows nothing
    but the message. Google's launcher on Android 17 starts it with the app's process ended (task 1). It works on
    `@ApplicationScope`, an exception to the rule for scopes: it waits for the session first, and a sign-in ends the
    account's scope. The save itself runs through `AccountWrites`.
14. **No exercise among them.** The one opened last was built as a fifth and taken out again (2027-01-02): Google's launcher
    on Android 17 shows four, and its search did not find the fifth. iOS puts exercises into Spotlight; Android has nothing
    like it.
15. **Signing out removes them all,** with the pinned ones turned off, through a `SignOutCleaner`. They come back at the next
    sign-in.
16. **No voice.** Assistant phrases wait for spike S11.

## Who tells whom

| Interface in `:core:common` | Made by | Used by |
| --- | --- | --- |
| `KnowledgeNotes`: adds a note | wellbeing's data | the share window |
| `SharedToInbox`: adds a text, as shared | check-ins' data | the share window |
| `CaptureGateway`, `SessionReading`, `DayAtAGlance` | there already | the share window; Log Water |

The window is a new feature, `share` (`domain`, `ui`; it stores nothing, so it has no `data`). The shortcuts live in `:app`,
which alone knows `MainActivity`.

## Tasks

- [ ] **1. Trial, before the rest of the shortcuts.** On Android 9 and 17, `minified`: can the launcher start an activity that is
  not exported from a shortcut, with the app's process ended? Does the glass reach the server when that activity closes at
  once? What is found changes decision 13 if it must.
- [ ] **2. Domain of `share`.** What was shared, from an intent's text and subject, with iOS's rules and decision 3; the bodies
  of both saves; when logging is offered. Tests for each rule.
- [ ] **3. The two interfaces,** with their answers in wellbeing's and check-ins' data, and tests against a stub server: what is
  sent, the source, a refusal.
- [ ] **4. The window.** Each state of decisions 4 to 9. Pictures: choosing a link, choosing a text, reading, saved, failed,
  signed out, not reached, nothing to save, the AI question; in light, dark, font scale 2.0 and pt-PT.
- [ ] **5. The shortcuts** of decisions 10 to 15, with tests for the order, the package, the language and the sign-out.
- [ ] **6. Proof on devices,** Android 9 and 17, `debug` and `minified`: a flow that shares with `am start` to each of the three
  places and compares what the server holds; the process ended before; signed out; AI refused; each shortcut.
- [ ] **7. Review** of the whole branch, its fixes, and the docs: the two parity rows, design 11.4, `HANDOFF.md`, `BACKLOG.md`.
