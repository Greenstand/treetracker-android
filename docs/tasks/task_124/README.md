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

The screen the user is on stays; a capture session already running keeps the flow it started with.

## Tests

- `OrgLinkApplierTest`, `OrgDeepLinkTest` (`parseOrgLink`).
- Validating flow `e2e/flows/org-app-link-while-running.yaml` (org-config, `app-link` seed).
