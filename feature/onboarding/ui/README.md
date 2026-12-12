# :feature:onboarding:ui

The onboarding wizard: six steps from welcome to the notification primer.

`WizardViewModel` reads the account's profile and its saved draft once, when the wizard opens (a submitted draft starts over: the server sent the account back), saves every change, sends the answers on leaving the goal step, sends a refused field back to its step, and finishes after the notification primer. `WizardUiState.loaded` stays false until the draft is read, so a resumed step is the first frame drawn.

Spec: `docs/feature-specs/onboarding.md`. Ports `K/khepri/Features/Onboarding/Wizard/WizardModel.swift`, `WizardView.swift`, `WizardSteps.swift`.
