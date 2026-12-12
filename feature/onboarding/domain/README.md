# :feature:onboarding:domain

The onboarding wizard's answers and steps. Pure Kotlin.

`WizardDraft` holds the answers and the current step, and decides when Continue is allowed (`canContinue`, the server's minimums; its maximums come back as field errors) and where Back goes (`previous`: not before Health once `submitted`). `WizardStep.forField` maps a server field error key to the step that asks for it. `SubmitOnboarding` sends the answers through `AccountWrites`, reloads goals and profile, and tells `OnboardingGateway` the server has them; `FinishOnboarding` drops the draft and opens the tabs.

Spec: `docs/feature-specs/onboarding.md`. Ports `K/khepri/Features/Onboarding/Wizard/WizardModel.swift`.
