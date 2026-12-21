# Task 121 - One debug link that seeds the app for a flow

## Goal

Let a validation flow start from a ready state (an admin and other planters, orgs with their own
setup and capture steps, captured trees) by opening one link, instead of signing up through the UI
or relying on a runner script to seed the device first.

## Changes

- `treetracker-e2e://seed` in the debug-only `E2eActivity`: parameters `user`, `org`, `orgSetup`,
  `orgCapture`, `trees`, `lat`/`lon`, `note`, `screen` (plus the existing `storage` and
  `syncChecks`). Debug builds only; dev builds ignore it.
- `E2eSeed` parses and checks the link; `E2eSeeder` applies it through `OrgRepo.addOrgFromRemoteConfig`,
  `AgentAccountCreator` and `AgentTreeCapturer`, in that order (orgs, accounts, trees).
- A failed link now shows its reason in a toast, and a seed link writes `ready` or the error to
  `files/e2e-setup-result.txt`, as `setup` does.
- The link adds its data once, even when Android recreates the activity (a language change).
- `orgSetup` must start with `user-select` and `orgCapture` with `capture`: the app always opens those
  first, so any other start would silently skip a step.
- Flow `e2e/flows/seed-link.yaml` (tag `seed`), `E2eSeedTest` and `E2eActivityTest`.
- Docs: "One link that seeds the app" in `e2e/README.md`; the validating-flow skill points to it.
