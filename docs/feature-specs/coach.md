# Feature spec: coach

> Modules `:feature:coach:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Conversation list:** normal or reflection threads, swipe to delete, empty state "Start a Conversation", custom header with the animated ring.
- **Thread** (`ConversationStore`): streamed reply; inline exercise cards (open the exercise sheet); tool approval card (approve or deny, 300 s call); thumbs up/down; attachments (photo, PDF, docx, xlsx, csv, txt, json, up to 8 MB); dictation; stop button; interrupted replies recovered; a reflection thread can end.
- **Quick coach:** hold the orb, speak, a rising card shows the reply, read aloud sentence by sentence with other audio ducked (`ReplySpeaker.swift`), approvals, "Open in chat". Mute setting.
- **Memories:** keep or discard proposals; pinned / normal / excluded; edit; forget; add.
- **Decisions:** list, new decision sheet, outcome "Did it hold?", deep link to one decision, calibration.
- **API:** conversations list/start/get/delete, reply and resume (SSE), attachments, `decideToolCalls`, `rateMessage`, `getExercise`, `searchExercises`, memories (8), decisions (6).
- **Cache:** conversation list and the last page of each opened thread.
- **Tests to port:** SSE decoding, reply recovery.


## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Coach/ChatAttachmentViews.swift` | 99 |
| `K/khepri/Features/Coach/CoachActivity.swift` | 98 |
| `K/khepri/Features/Coach/CoachHeader.swift` | 300 |
| `K/khepri/Features/Coach/CoachScreen.swift` | 152 |
| `K/khepri/Features/Coach/CoachService.swift` | 173 |
| `K/khepri/Features/Coach/ConversationStore.swift` | 394 |
| `K/khepri/Features/Coach/ConversationView.swift` | 326 |
| `K/khepri/Features/Coach/ExerciseViews.swift` | 179 |
| `K/khepri/Features/Coach/ReplyRecovery.swift` | 54 |
| `K/khepri/Features/Decisions/DecisionsScreen.swift` | 217 |
| `K/khepri/Features/Memories/MemoriesScreen.swift` | 251 |
| `K/khepri/Features/QuickCoach/CoachOrb.swift` | 105 |
| `K/khepri/Features/QuickCoach/QuickCoachOverlay.swift` | 291 |
| `K/khepri/Features/QuickCoach/QuickCoachSession.swift` | 246 |

## Where Android differs

- **Replies in the background.** iOS asks for background time. Android has no such call, so while a reply, an upload or an approval runs, a short foreground service holds a quiet notification, "Your coach is replying" (API 34+). Below API 34, and wherever Android refuses to start it, nothing holds the work: a reply cut in the background is collected from the server on return, as iOS recovers one.
- **Quick coach is typed until Phase 4.** The orb opens the overlay on a tap or a hold, with the keyboard up. Dictation, the spoken reply and the mute setting come with Phase 4.
- **Markdown: the same as iOS, not a difference.** Both parse inline only (iOS `inlineOnlyPreservingWhitespace`): emphasis, strong, inline code, links and line breaks. Lists and headings stay as their text.
- **Exercise cards** show the movement's name and a generic figure and open the exercise sheet. The drawn animation and the muscle line come with Lane B's renderer. Until then the sheet is a placeholder.
- **Attachments** offer Photo Library (the system photo picker) and Files (the document picker, limited to the server's types). Take Photo is not offered yet; `PhotoCaptures` (`:core:common`, from plan import) makes it possible without `FileProvider`.
- **No store-review prompt** after a good reply: Play's in-app review library is a new dependency and waits for the owner. The reply is counted already (`ReviewPrompter.recordSuccess`), by the same rule as the header's "is done".
- **Memories:** iOS's context menu is a touch-and-hold menu, also offered to TalkBack as custom actions, and a swipe forgets. Forget and delete hide the row with Undo instead of a confirm dialog. The server hears of the change when the snackbar goes or the screen is left.
- **Decisions:** one decision opens on its own pushed screen (the same one a link opens). iOS uses a sheet over the list. New Decision stays a sheet.
- **The thread's last page is cached** to paint the first frame. iOS loads it every time. Nothing is decided from the cache: the composer and Allow wait for the server's answer.
- **Memories and Decisions** are opened by `khepri://memories` and `khepri://decisions` until Lane D's More list draws its rows.
- **"Ask the coach about this"** has its route and its draft (covered by tests). The only iOS button that sends it is on the daily post, which this port does not draw yet.

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
