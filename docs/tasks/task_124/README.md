# Task 124 - Org link ignored while the app is running (#1481)

## Bug

With the app in the background, tapping an org link only brought the app to the front. The org was
not applied and nothing said so; the same link worked at cold start.

## Cause

`TreeTrackerActivity` is `singleTask`, so a link reaching the running app arrives in
`onNewIntent`. Only `onCreate` read the intent (`parseStartRoute` → splash), so the link was dropped.

## Fix

- `parseOrgLink(intent)` (`OrgDeepLink.kt`) reads the org of a link intent.
- `TreeTrackerActivity.onNewIntent` applies it with `OrgLinkApplier.applyWhileRunning`:
  - the org becomes current at once (the stored org if it is on the device, else a minimal org),
    so a capture setup started right after the tap already uses it;
  - then Remote Config is fetched and, when it has the org, its full config replaces that. An org
    already on the device keeps its config when Remote Config can't be reached.
- `OrgLinkApplier.apply` holds the splash screen's cold-start logic (fetch first, then add), moved
  out of `SplashScreenViewModel` unchanged.
- `OrgRepo.useLinkedOrg` makes a stored org current as the link's org (also records it as linked,
  as `addMinimalOrg` / `addOrgFromRemoteConfig` do).

Details:

- Links are applied one at a time (`Mutex` in the shared `OrgLinkApplier`, used by the splash screen
  too), so the last link tapped wins even when an earlier one's Remote Config answers later.
- A second link tapped while running cancels the first one's Remote Config refresh, so it is current
  at once instead of after up to 10 s.
- A link tapped while the splash screen waits (e.g. on the permission dialog) is newer than the link
  the app was opened with, so the splash screen then skips its own.
- The work runs in `OrgLinkApplier`'s own scope, not the activity's, so recreating the activity
  (e.g. a language change) does not cancel the Remote Config refresh.
- `OrgRepo.ensureInitialized` runs one init at a time: after process death, Root's gate and a link
  delivered to the recreated activity could both init, and the later one could put the default org
  back in memory.

Limits: the screen the user is on stays. Capture setup reads the org when it starts from the
Dashboard, so a setup already open when the link arrives (e.g. the user is on Add org and goes back
one step to user select) keeps its steps until the user returns to the Dashboard. A capture session
already running keeps its flow, but screens that read org features when they open (force note) see
the new org. If a setup starts before Remote Config answers (up to 10 s), it uses the minimal org's
steps.

## Tests

- `OrgLinkApplierTest`, `OrgDeepLinkTest` (`parseOrgLink`).
- Validating flow `e2e/flows/org-app-link-while-running.yaml` (org-config, `app-link` seed).
