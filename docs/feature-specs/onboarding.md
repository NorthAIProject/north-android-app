# Feature spec: onboarding

> Modules `:feature:onboarding:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Wizard, six steps** (`WizardModel.swift`): welcome (3D mascot), focus areas (fitness, health, work, learning, personal), coaching style (direct, supportive, socratic, or custom text), first goal, Health permission primer, notifications primer. Draft saved per user; resumes after quit. Sign Out available.
- **Tour:** three steps (Today, Coach, Training) as a spotlight cut-out drawn with Canvas. Completion per device; Settings → "Show Me Around" restarts it.
- **API:** `completeOnboarding`.

## Where Android differs (Lane F, 2026-12-12)

- **The draft is cleared at sign-out** (`WizardDraftStore` is a `SignOutCleaner`); iOS keeps it. A phone may be shared, and the draft holds goals in the person's own words. It is kept per user (`wizard.draft.<userId>`) and written only while that user's onboarding is open.
- **Sending the answers marks the session onboarded** (`OnboardingGateway.answersSaved`), as a `/me` answer does: a launch with no connection after the Health step opens on the tabs, not on `Failed`. The primers after the submit are skipped then, as iOS skips them when `/me` says onboarded.
- **The goal field has a floating label** rather than iOS's placeholder, so it keeps its name once typed. There is no dictation button: Android keyboards carry voice typing.
- **The Health step opens Health Connect's own screen** and goes on to Notifications whatever was answered. A phone without Health Connect goes straight on.
- **Only a new yes switches the sync on.** What the phone had allowed already may be another account's answer, and with everything allowed Android shows no screen; iOS switches it on either way. Settings has the switch.
- **The first sync begins when the wizard ends**, not during it: the account is not signed in before that. If Android ends the app behind Health Connect's screen, the answer is lost and the sync stays off.
- **The welcome step shows the emblem** until the mascot art is cleared for the public repo (owner gate) and Phase 5 brings the 3D mascot.
- **No step takes input until its slide settles**; the incoming step is drawn over the outgoing one, so a double tap would otherwise reach the next step's Continue.
- **The tour** (`GuidedTour` in `:core:navigation`, drawn by `GuidedTourHost` over `MainTabs`): starts and draws only when the consent answer is known and does not ask, and the selected tab is at its root (no sheet, no pushed or full-screen route). While it runs the tabs take no touch, no keyboard focus and no TalkBack focus; Back skips it; the callout is a pane with a Skip action. The callout moves to the top when the lit element is below the middle (iOS keeps it at the bottom). The finished flag lives in the device's own DataStore file and survives sign-out, as iOS's `UserDefaults` flag does. A screen marks what a step lights up with `Modifier.tourAnchor(step)`; Today marks the next-step card, or the stat grid without one.


## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Onboarding/Wizard/Mascot3D/Mascot3DView.swift` | 194 |
| `K/khepri/Features/Onboarding/Wizard/Mascot3D/MascotMotion.swift` | 150 |
| `K/khepri/Features/Onboarding/Wizard/WizardModel.swift` | 259 |
| `K/khepri/Features/Onboarding/Wizard/WizardSteps.swift` | 295 |
| `K/khepri/Features/Onboarding/Wizard/WizardView.swift` | 140 |
| `K/khepri/Features/Tour/GuidedTour.swift` | 92 |
| `K/khepri/Features/Tour/TourSpotlight.swift` | 105 |

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
