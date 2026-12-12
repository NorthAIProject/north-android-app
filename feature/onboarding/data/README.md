# :feature:onboarding:data

The onboarding wizard's draft on disk and its `POST /onboarding`.

`OnboardingRepositoryImpl` sends the answers (`OnboardingMappers.toRequest`: the preset's wire value, the custom text only for a custom style, trimmed) and keeps each user's draft in `WizardDraftStore`, a DataStore file `onboarding_drafts` with one JSON value per user (`wizard.draft.<userId>`). The store is a `SignOutCleaner`: every draft goes at sign-out (iOS keeps them). An unreadable draft reads as none.

Spec: `docs/feature-specs/onboarding.md`. Ports `K/khepri/Features/Onboarding/Wizard/WizardModel.swift` (`WizardDraft`, `submit`).
